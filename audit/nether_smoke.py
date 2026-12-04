"""Runtime smoke, not a visual or performance acceptance test."""
import collections,json,pathlib,queue,re,shutil,subprocess,threading,time
from chunk_compare import chunk,states
ROOT=pathlib.Path.cwd();SERVER=ROOT/"audit-server";OUT=ROOT/"audit-results"
OUT.mkdir(exist_ok=True)
ARGS=SERVER/"libraries/net/neoforged/neoforge/21.1.242/unix_args.txt"
(SERVER/"eula.txt").write_text("eula=true\n")
(SERVER/"server.properties").write_text(
    "level-seed=123456789\nlevel-name=world\nonline-mode=false\nserver-ip=127.0.0.1\n"
    "server-port=25565\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\n"
    "max-tick-time=-1\nallow-nether=true\n")
(SERVER/"mods").mkdir(exist_ok=True)
shutil.copy2(ROOT/"build/libs/boreholes-0.2.2.jar",SERVER/"mods/boreholes-0.2.2.jar")
log=open(OUT/"server.log","w",encoding="utf-8")
q=queue.Queue()
p=subprocess.Popen(["java","-Xms1G","-Xmx4G","-XX:ActiveProcessorCount=4","@"+str(ARGS),"nogui"],
    cwd=SERVER,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
def reader():
    for line in p.stdout:
        log.write(line);log.flush();q.put(line)
threading.Thread(target=reader,daemon=True).start()
def send(cmd):
    p.stdin.write(cmd+"\n");p.stdin.flush()
def wait(pred,timeout):
    end=time.monotonic()+timeout
    while time.monotonic()<end:
        if p.poll() is not None: raise RuntimeError(f"Server exited {p.returncode}")
        try: line=q.get(timeout=1)
        except queue.Empty:continue
        if pred(line):return line
    raise TimeoutError("Expected output not received")
def nether(cmd):send("execute in minecraft:the_nether "+cmd)
records={}
def save(): (OUT/"smoke.json").write_text(json.dumps(records,indent=2))
try:
    wait(lambda l:"Done (" in l,360)
    send("gamerule doMobSpawning false")
    send("gamerule randomTickSpeed 0")
    for i,kind in enumerate(["nether_heart","hell_geode","forsaken_causeway","nether_spine"]):
        origin=6000+i*12000
        nether(f"positioned {origin} 70 {origin} run boreholes locate {kind} 8192")
        line=wait(lambda l:bool(re.search(r"\[-?\d+,\s*-?\d+,\s*-?\d+\]",l)) or "No formation" in l,240)
        m=re.search(r"\[(-?\d+),\s*(-?\d+),\s*(-?\d+)\]",line)
        if not m:raise RuntimeError(f"Locator failed {kind}: {line}")
        x,y,z=map(int,m.groups());cx,cz=x//16,z//16
        radius=2 if kind!="nether_heart" else 1
        x0,z0=(cx-radius)*16,(cz-radius)*16
        x1,z1=(cx+radius)*16,(cz+radius)*16
        records[kind]={"center":[x,y,z],"radius_chunks":radius,"loaded":False};save()
        if kind=="hell_geode":
            nether(f"positioned {x} {y} {z} run boreholes locate {kind} 8192")
            line2=wait(lambda l:bool(re.search(r"\[-?\d+,\s*-?\d+,\s*-?\d+\]",l)) or "No eligible" in l,180)
            m2=re.search(r"\[(-?\d+),\s*(-?\d+),\s*(-?\d+)\]",line2)
            if not m2:raise RuntimeError(f"Next formation not found: {line2}")
            nx,ny,nz=map(int,m2.groups())
            assert (nx-x)**2+(nz-z)**2>2500
            records[kind]["next_center"]=[nx,ny,nz];save()
        nether(f"run forceload add {x0} {z0} {x1} {z1}")
        wait(lambda l:"force" in l.lower() and ("marked" in l.lower() or "already" in l.lower()),60)
        checks=" ".join(f"if loaded {a} 64 {b}" for a in range(x0,x1+1,16) for b in range(z0,z1+1,16))
        marker=f"NETHER_READY_{kind}"
        start=time.monotonic()
        while True:
            if time.monotonic()-start>240:raise TimeoutError(kind)
            nether(f"{checks} run say {marker}")
            try:wait(lambda l:marker in l,3);break
            except TimeoutError:pass
        records[kind]["loaded"]=True
        if kind=="nether_heart":
            nether(f"if block {x} {y} {z} minecraft:gold_block run say HEART_CENTER_GOLD")
            wait(lambda l:"HEART_CENTER_GOLD" in l,20)
            records[kind]["center_gold"]=True
        if kind=="forsaken_causeway":
            nether(f"if block {x} {y-3} {z} minecraft:red_nether_bricks run say CAUSEWAY_ANCHOR_MASONRY")
            wait(lambda l:"CAUSEWAY_ANCHOR_MASONRY" in l,30)
            records[kind]["anchor_masonry"]=True
        print(json.dumps({kind:records[kind]}),flush=True);save()
        nether("run forceload remove all")
        wait(lambda l:"force" in l.lower() and ("removed" in l.lower() or "unmarked" in l.lower()),60)
    send("save-all flush")
    wait(lambda l:"Saved the game" in l,90)
finally:
    try:
        if p.poll() is None:send("stop");p.wait(timeout=90)
    finally:
        if p.poll() is None:p.kill()
        log.close()
region=SERVER/"world/DIM-1/region";cache={}
interesting={"minecraft:gold_block","minecraft:ancient_debris","minecraft:nether_bricks","minecraft:polished_blackstone",
    "minecraft:red_nether_bricks","minecraft:nether_brick_fence","minecraft:polished_blackstone_slab","minecraft:gilded_blackstone","minecraft:quartz_block","minecraft:nether_quartz_ore","minecraft:bone_block","minecraft:calcite","minecraft:basalt","minecraft:blackstone","minecraft:lava"}
for kind,record in records.items():
    x,y,z=record["center"];r=record["radius_chunks"];counts=collections.Counter();full=0
    for cx in range(x//16-r,x//16+r+1):
        for cz in range(z//16-r,z//16+r+1):
            c=chunk(region,cx,cz,cache)
            if c is None:continue
            if c.get("Status")=="minecraft:full":full+=1
            for sec in c.get("sections",[]):
                names={v:json.loads(v)[0] for v in set(states(sec))}
                counts.update(names[v] for v in states(sec) if names[v] in interesting)
    record["full_chunks"]=full
    record["block_counts"]=dict(counts);save()
    assert full==(r*2+1)**2,(kind,full)
    if kind=="nether_heart":assert counts["minecraft:gold_block"]>=1 and counts["minecraft:nether_bricks"]>0
    if kind=="hell_geode":assert counts["minecraft:quartz_block"]>0
    if kind=="nether_spine":assert counts["minecraft:bone_block"]>100
    if kind=="forsaken_causeway":assert counts["minecraft:red_nether_bricks"]>40 and counts["minecraft:nether_brick_fence"]>10 and counts["minecraft:polished_blackstone_slab"]>10
    if kind=="nether_spine":assert counts["minecraft:gilded_blackstone"]>0 and counts["minecraft:polished_blackstone"]>0
print(json.dumps(records,indent=2),flush=True)
