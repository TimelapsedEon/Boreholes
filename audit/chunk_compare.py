"""Compare semantic block-state arrays, not compressed region bytes or palette indices."""
import gzip, hashlib, io, json, pathlib, struct, zlib

class NBT:
    def __init__(self,data): self.s=io.BytesIO(data)
    def unpack(self,fmt): return struct.unpack(">"+fmt,self.s.read(struct.calcsize(">"+fmt)))[0]
    def string(self): return self.s.read(self.unpack("H")).decode("utf-8","replace")
    def payload(self,t):
        if t in (1,2,3,4,5,6): return self.unpack({1:"b",2:"h",3:"i",4:"q",5:"f",6:"d"}[t])
        if t==7: return self.s.read(self.unpack("i"))
        if t==8: return self.string()
        if t==9:
            kind=self.unpack("B");n=self.unpack("i")
            return [self.payload(kind) for _ in range(n)]
        if t==10:
            d={}
            while True:
                kind=self.unpack("B")
                if kind==0:return d
                name=self.string();d[name]=self.payload(kind)
        if t in (11,12):
            n=self.unpack("i");fmt="i" if t==11 else "q"
            return struct.unpack(">"+str(n)+fmt,self.s.read(n*(4 if t==11 else 8)))
        raise ValueError(f"Unknown NBT tag {t}")
    def read(self):
        t=self.unpack("B");self.string();return self.payload(t)

def chunk(path,cx,cz,files):
    key=(cx//32,cz//32)
    if key not in files:
        file=path/f"r.{key[0]}.{key[1]}.mca"
        files[key]=file.read_bytes() if file.exists() else None
    raw=files[key]
    if raw is None:return None
    pos=((cz%32)*32+cx%32)*4
    off=int.from_bytes(raw[pos:pos+3],"big")*4096
    if not off:return None
    length=int.from_bytes(raw[off:off+4],"big");kind=raw[off+4]
    data=raw[off+5:off+4+length]
    if kind&128:
        data=(path/f"c.{cx}.{cz}.mcc").read_bytes();kind&=127
    if kind==1:data=gzip.decompress(data)
    elif kind==2:data=zlib.decompress(data)
    elif kind!=3:raise ValueError(f"Unsupported compression {kind}")
    return NBT(data).read()

AIR='["minecraft:air",{}]'
def states(section):
    bs=section.get("block_states",{})
    palette=bs.get("palette",[])
    vals=[json.dumps([p["Name"],p.get("Properties",{})],sort_keys=True,separators=(",",":")) for p in palette]
    if not vals:return [AIR]*4096
    if len(vals)==1:return vals*4096
    bits=max(4,(len(vals)-1).bit_length());per=64//bits;mask=(1<<bits)-1
    data=bs["data"]
    if len(data)!=(4096+per-1)//per:raise ValueError("Unexpected section packing")
    return [vals[(data[i//per]>>((i%per)*bits))&mask] for i in range(4096)]

def snapshot(path,coords,radius):
    files={};report={}
    for kind,(x,_,z) in coords.items():
        area={}
        for cx in range(x//16-radius,x//16+radius+1):
            for cz in range(z//16-radius,z//16+radius+1):
                key=f"{cx},{cz}";c=chunk(path,cx,cz,files)
                if c is None: area[key]={"missing":True};continue
                sections={s["Y"]:s for s in c.get("sections",[])}
                hashes={}
                # Canonicalize absent sections as air and use Overworld build limits.
                for y in range(-4,20):
                    blocks=states(sections.get(y,{}))
                    hashes[str(y)]=hashlib.sha256("\0".join(blocks).encode()).hexdigest()
                area[key]={"status":c.get("Status"),"sections":hashes}
        report[kind]=area
    return report

def compare(snapshots):
    pairs=[]
    for a,b in [("old1","new1"),("new2","old2"),("old1","old2"),("new1","new2")]:
        if a not in snapshots or b not in snapshots:continue
        regions={}
        for kind,region in snapshots[a].items():
            missing=[];different=[];section_count=0
            for key,chunk in region.items():
                other=snapshots[b][kind].get(key,{})
                if chunk.get("missing") or other.get("missing") or chunk.get("status")!="minecraft:full" or other.get("status")!="minecraft:full":
                    missing.append(key);continue
                ys=[y for y,digest in chunk["sections"].items() if other["sections"].get(y)!=digest]
                if ys:different.append({"chunk":key,"sections":ys});section_count+=len(ys)
            regions[kind]={"checked_chunks":len(region)-len(missing),"different_chunks":len(different),"different_sections":section_count,"unverified_chunks":missing,"differences":different}
        pairs.append({"a":a,"b":b,"regions":regions})
    return pairs
