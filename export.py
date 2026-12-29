# Turns models/ into one Java pack, one Bedrock pack, rig.txt (the bones the plugin moves) and Gait.java (how they move). No Mojang textures.
# Each sheet is 128 x 256. X.png is everything, X_fire.png only the fire, X_bedrock.png both, with a low alpha where it shines by itself.
import json,os,shutil,zipfile
import motion,bedrock
os.chdir(os.path.dirname(os.path.abspath(__file__))); NS='oddblazes'; n4=lambda q: round(q,4)+0
LOOKS=['burnt','soul','ashes','brick','knight_iron','knight_soul','knight_rusted','knight_gilded']; M={l:json.load(open(f'models/{l}.json')) for l in LOOKS}; POSES=json.load(open('models/poses.json'))
def w(p,o): os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,'w'),indent=1)
for d in('jpack','bpack'): shutil.rmtree(d,ignore_errors=True)
J=f'jpack/assets/{NS}'; os.makedirs(J+'/textures/item'); os.makedirs('bpack/textures/entity'); os.makedirs('plug/src/blazes',exist_ok=True)
w('jpack/pack.mcmeta',{"pack":{"description":"New blazes and fire knights","min_format":97,"max_format":97}}); w(f'{J}/items/nothing.json',{"model":{"type":"minecraft:empty"}})
rig=[]; geos=[]; poses={}; TINT=[{"type":"minecraft:custom_model_data","index":0,"default":16777215}]             # white until the plugin turns it red for a moment after a hit
for look in LOOKS:
    m=M[look]; kind=m['kind']; rig.append(f"look {look} {kind} {m['size']}")
    for s in('','_fire'): shutil.copy(f'models/{look}{s}.png',f'{J}/textures/item/{look}{s}.png')
    shutil.copy(f'models/{look}_bedrock.png',f'bpack/textures/entity/blazes_{look}.png')
    for part,bones in(('',m['bones']),('_shot',m.get('shot',[]))):
        geo=[]
        for b in bones:
            n,pv=b['name'],b['pivot']; els=[]; cubes=[]
            for c in b['boxes']:
                lo,hi,F,turn=c['from'],c['to'],c['faces'],c.get('turn'); kinds=[x[4] for x in F.values()]
                q={"origin":[n4(-hi[0]),n4(lo[1]),n4(lo[2])],"size":[n4(hi[k]-lo[k]) for k in range(3)],"uv":{}}
                for k,(u,v,fw,fh,_) in F.items(): a1,b1,a2,b2=(u,v+fh,u+fw,v) if k=='down' else (u,v,u+fw,v+fh); q["uv"][k]={"uv":[a2,b2],"uv_size":[a1-a2,b1-b2]} if k in('up','down') else {"uv":[a1,b1],"uv_size":[a2-a1,b2-b1]}
                if turn: a=c['around']; q["pivot"]=[n4(-a[0]),n4(a[1]),n4(a[2])]; q["rotation"]=[-turn[0]+0,-turn[1]+0,turn[2]]
                cubes.append(q)
                for fire in(False,True): # the fire is a second skin a hair above the first, and shines in the dark
                    G={k:x for k,x in F.items() if (x[4]!='no' if fire else x[4]!='hot')}
                    if not G: continue
                    e_=.02 if fire and 'some' in kinds else 0
                    e={"from":[n4(8+lo[k]-pv[k]-e_) for k in range(3)],"to":[n4(8+hi[k]-pv[k]+e_) for k in range(3)],**({"light_emission":15,"shade":False} if fire else {}),"faces":{}}
                    for k,(u,v,fw,fh,_) in G.items(): a1,b1,a2,b2=(u,v+fh,u+fw,v) if k=='down' else (u,v,u+fw,v+fh); e["faces"][k]={"uv":[a1/8,b1/16,a2/8,b2/16],"texture":"#fire" if fire else "#skin","tintindex":0}
                    if turn: ax=[k for k in range(3) if turn[k]]; assert len(ax)==1,(look,n); e["rotation"]={"origin":[n4(8+a[k]-pv[k]) for k in range(3)],"axis":'xyz'[ax[0]],"angle":turn[ax[0]]}
                    assert all(-16<=x<=32 for x in e["from"]+e["to"]),(look,n,e["from"],e["to"]); els.append(e)
            if els: w(f'{J}/models/item/{look}_{n}.json',{"textures":{"skin":f"{NS}:item/{look}","fire":f"{NS}:item/{look}_fire","particle":f"{NS}:item/{look}"},"elements":els}); w(f'{J}/items/{look}_{n}.json',{"model":{"type":"minecraft:model","model":f"{NS}:item/{look}_{n}","tints":TINT}})
            if not part: rig.append(' '.join(map(str,['bone',n,b['parent'] or '-',*map(n4,pv),*map(n4,b['rot']),1 if els else 0])))
            g={"name":n,"pivot":[-pv[0]+0,pv[1],pv[2]]}
            if b['parent']: g["parent"]=b['parent']
            if any(b['rot']): g["rotation"]=[-b['rot'][0]+0,-b['rot'][1]+0,b['rot'][2]]
            geo.append(g)
            if n=='shot': g=dict(name='whirl',pivot=[0,0,0],parent='shot'); geo.append(g)
            elif cubes and n in motion.scales(kind): g=dict(name=n+'_c',pivot=g['pivot'],parent=n); geo.append(g)
            if cubes: g["cubes"]=cubes
        if geo: geos.append({"description":{"identifier":f"geometry.oddblazes.{look}{part}","texture_width":128,"texture_height":256,"visible_bounds_width":5,"visible_bounds_height":5,"visible_bounds_offset":[0,1,0]},"bones":geo})
    poses[look]=POSES if kind=='knight' else {b['name']:b['pivot'] for b in m['bones'] if b['name'].startswith('rod_')}
open('rig.txt','w').write('\n'.join(rig)+'\n'); w('bpack/models/entity/oddblazes.geo.json',{"format_version":"1.12.0","minecraft:geometry":geos})
kinds=[(l,M[l]['kind']) for l in LOOKS]; open('plug/src/blazes/Gait.java','w').write(motion.java(kinds,poses)); bedrock.write(w,kinds,poses,{l:{b['name'] for b in M[l]['bones']} for l in LOOKS})
shutil.copy('models/icon.png','jpack/pack.png'); shutil.copy('models/icon.png','bpack/pack_icon.png')
def pack(d,out): # fixed dates, so the same model always gives the same file
    with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
        for r,ds,fs in os.walk(d):
            ds.sort()
            for f in sorted(fs): i=zipfile.ZipInfo(os.path.relpath(os.path.join(r,f),d),(2026,1,1,0,0,0)); i.compress_type=zipfile.ZIP_DEFLATED; z.writestr(i,open(os.path.join(r,f),'rb').read())
pack('jpack',f'{NS}-java.zip'); pack('bpack',f'{NS}.mcpack'); print(len(LOOKS),'looks, java',os.path.getsize(f'{NS}-java.zip'),'bedrock',os.path.getsize(f'{NS}.mcpack'))
