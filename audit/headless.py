"""Fixed-coordinate headless A/B regression, two trials per version with reversed order."""
import json, pathlib, queue, re, shutil, subprocess, threading, time, statistics
ROOT=pathlib.Path.cwd()
SERVER=ROOT/"audit-server"
OUT=ROOT/"audit-results"
OUT.mkdir(exist_ok=True)
SEED=123456789
KINDS=["tepui","ribcage","caldera","crater","giant_shaft","giant_cenote"]
RADIUS=5 # 11x11 requested chunks, plus Minecraft's dependent neighboring chunks
MODS={"old":ROOT/"audit-baseline/build/libs/boreholes-0.1.8.jar","new":ROOT/"build/libs/boreholes-0.1.9.jar"}
ARGS=SERVER/"libraries/net/neoforged/neoforge/21.1.242/unix_args.txt"
(SERVER/"eula.txt").write_text("eula=true\n")
(SERVER/"server.properties").write_text(
    f"level-seed={SEED}\nlevel-name=world\nonline-mode=false\nserver-ip=127.0.0.1\n"
    "server-port=25565\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\n"
    "max-tick-time=-1\nallow-nether=false\n")
class Server:
    def __init__(self,name,version):
        self.name=name
        shutil.rmtree(SERVER/"world",ignore_errors=True)
        shutil.rmtree(SERVER/"mods",ignore_errors=True)
        (SERVER/"mods").mkdir()
        mod=MODS[version]; shutil.copy2(mod,SERVER/"mods"/mod.name)
        self.q=queue.Queue()
        self.log=open(OUT/f"{name}.log","w",encoding="utf-8")
        self.p=subprocess.Popen(["java","-Xms1G","-Xmx4G","-XX:ActiveProcessorCount=4",
            "@"+str(ARGS),"nogui"],cwd=SERVER,stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
        def reader():
            for line in self.p.stdout:
                self.log.write(line); self.log.flush(); self.q.put(line)
        threading.Thread(target=reader,daemon=True).start()
        self.wait(lambda l:"Done (" in l,360)
        self.send("gamerule doMobSpawning false")
        self.send("gamerule doWeatherCycle false")
        self.send("gamerule randomTickSpeed 0")
    def send(self,cmd):
        self.p.stdin.write(cmd+"\n"); self.p.stdin.flush()
    def wait(self,pred,timeout):
        end=time.monotonic()+timeout
        while time.monotonic()<end:
            if self.p.poll() is not None: raise RuntimeError(f"{self.name} exited {self.p.returncode}")
            try: line=self.q.get(timeout=1)
            except queue.Empty: continue
            if pred(line): return line
        raise TimeoutError(f"{self.name}: expected output not received")
    def jcmd(self,*args):
        return subprocess.check_output(["jcmd",str(self.p.pid),*args],text=True,timeout=30)
    def locate(self,kind,i):
        origin=6000+i*12000
        self.send(f"execute positioned {origin} 100 {origin} run boreholes locate {kind} 512")
        line=self.wait(lambda l:bool(re.search(r"\[-?\d+,\s*-?\d+,\s*-?\d+\]",l)) or "not_found" in l or "No formation" in l,180)
        m=re.search(r"\[(-?\d+),\s*(-?\d+),\s*(-?\d+)\]",line)
        if not m: raise RuntimeError(f"Locator did not return coordinates: {line}")
        return tuple(map(int,m.groups()))
    def region(self,kind,x,z):
        cx,cz=x//16,z//16
        x0,z0=(cx-RADIUS)*16,(cz-RADIUS)*16
        x1,z1=(cx+RADIUS)*16,(cz+RADIUS)*16
        label=f"{self.name}_{kind}"
        target=OUT/f"{label}.jfr"
        self.jcmd("JFR.start",f"name={label}","settings=profile","dumponexit=false")
        start=time.monotonic()
        self.send(f"forceload add {x0} {z0} {x1} {z1}")
        self.wait(lambda l:"force" in l.lower() and ("marked" in l.lower() or "already" in l.lower()),60)
        # Check every requested chunk; a successful chain requires all to be loaded.
        checks=" ".join(f"if loaded {a} 64 {b}" for a in range(x0,x1+1,16) for b in range(z0,z1+1,16))
        marker=f"AUDIT_READY_{label}"
        while True:
            if time.monotonic()-start>240: raise TimeoutError(label)
            self.send(f"execute {checks} run say {marker}")
            try:
                self.wait(lambda l:marker in l,3); break
            except TimeoutError: pass
        elapsed=time.monotonic()-start
        self.jcmd("JFR.stop",f"name={label}",f"filename={target}")
        self.send("forceload remove all")
        self.wait(lambda l:"force" in l.lower() and ("removed" in l.lower() or "unmarked" in l.lower()),30)
        row={"server":self.name,"kind":kind,"x":x,"z":z,"requested_chunks":121,"seconds":elapsed}
        print(json.dumps(row),flush=True)
        return row
    def close(self):
        try:
            if self.p.poll() is None:
                self.send("stop")
                self.p.wait(timeout=90)
        finally:
            if self.p.poll() is None: self.p.kill()
            self.log.close()

results=[];coords={"tepui":[1256,0,7404],"ribcage":[18678,0,18757],"caldera":[31573,0,30471],"crater":[43191,0,41692],"giant_shaft":[54168,0,51848],"giant_cenote":[67176,0,64792]}
def persist():
    (OUT/"timings.json").write_text(json.dumps({"seed":SEED,"radius_chunks":RADIUS,"regions":coords,"timings":results},indent=2))
from chunk_compare import snapshot, compare
snapshots={}
for name,version in [("old1","old"),("new1","new"),("new2","new"),("old2","old")]:
    s=Server(name,version)
    try:
        for i,kind in enumerate(KINDS):
            x,_,z=coords[kind]
            # Compare locator predictions too, but fixed generation regions must not move.
            found=s.locate(kind,i)
            print(json.dumps({"server":name,"locator":kind,"prediction":found,"reference":[x,z]}),flush=True)
            results.append(s.region(kind,x,z));persist()
    finally: s.close()
    snapshots[name]=snapshot(SERVER/"world"/"region",coords,RADIUS)
    (OUT/f"{name}.blocks.json").write_text(json.dumps(snapshots[name],indent=2))
    if len(snapshots)>1:
        report=compare(snapshots)
        (OUT/"block-comparison.json").write_text(json.dumps(report,indent=2))
        print(json.dumps({"block_comparison":report}),flush=True)
# Read sampled JVM stacks. Inclusive samples identify candidates, not exact wall-clock attribution.
for recording in OUT.glob("*.jfr"):
    with open(recording.with_suffix(".summary.txt"),"w") as f:
        subprocess.run(["jfr","summary",str(recording)],stdout=f,check=True)
    raw=subprocess.check_output(["jfr","print","--json","--stack-depth","128","--events","jdk.ExecutionSample,jdk.NativeMethodSample",str(recording)],text=True)
    events=json.loads(raw)["recording"]["events"]
    counts={}; mod_samples=0
    for event in events:
        frames=(event["values"].get("stackTrace") or {}).get("frames",[])
        methods=set()
        for frame in frames:
            m=frame.get("method",{});name=m.get("type",{}).get("name","").replace("/",".")
            if name.startswith("com.timelapsedeon.boreholes."): methods.add(name+"."+m.get("name",""))
        if methods: mod_samples+=1
        for method in methods: counts[method]=counts.get(method,0)+1
    report={"samples":len(events),"mod_stack_samples":mod_samples,"inclusive_method_samples":sorted(counts.items(),key=lambda x:-x[1])}
    recording.with_suffix(".samples.json").write_text(json.dumps(report,indent=2))
