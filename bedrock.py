# The Bedrock half of the pack. The movement itself comes from motion.py.
import re,motion
def molang(e,names): # t -> query.life_time, everything else -> variable.name
    e=str(e); return re.sub(r'(?<![\w.])([a-z]\w*)(?![\w.(])',lambda q: 'query.life_time' if q[1]=='t' else 'variable.'+q[1] if q[1] in names else q[1],e)
def write(w,looks,poses,names):
    P=lambda n: f"query.property('blazes:{n}')"; all_=[l for l,_ in looks]; anims={}; look=P('look')
    for kind in motion.KINDS:
        mine=[l for l,k in looks if k==kind]; first=all_.index(mine[0]); vars_=set(motion.IN)|{n for n,_ in motion.pre(kind)}; tx=lambda e: molang(e,vars_); neg=lambda q: 0 if q==0 else f'0 - ({tx(q)})'
        for l in mine:
            bones={}; sc=motion.scales(kind)
            for b,a in motion.angles(kind,poses[l]).items():
                if b not in names[l]: continue
                a=(list(a)+[0]*6)[:6]; b_={"rotation":[neg(a[0]),neg(a[1]),tx(a[2]) if a[2]!=0 else 0]}
                if any(q!=0 for q in a[3:]): b_["position"]=[neg(a[3]),tx(a[4]) if a[4]!=0 else 0,tx(a[5]) if a[5]!=0 else 0]
                bones[b]=b_
                if b in sc: bones[b+'_c']={"scale":[tx(q) for q in sc[b]]}      # the cubes sit in a bone of their own, or whatever hangs from it would grow too
            anims[f'animation.oddblazes.{l}']={"loop":True,"bones":bones}
        ease=lambda n,to,by: f"variable.{n} = variable.{n} + ({to} - variable.{n}) * math.min(1, query.delta_time * {by});"
        says=[ease('w',P('angry'),6),"variable.w = variable.w < 0.02 ? 0 : variable.w;",ease('k',P('blow'),16)]
        if kind=='knight': says+=[ease('r',P('raise'),10),ease('g',P('point'),7),ease('c',P('kick'),18),f"variable.b = {P('kick')} ? 0 : math.clamp(variable.b + ({P('ball')} ? 0.55 : -6) * query.delta_time, 0, 1);"]
        turn=12 if kind=='knight' else 30; pre=says+[ease('m',"math.min(query.modified_move_speed * 4.0, 1.0)",5),f"variable.hy = math.clamp(query.target_y_rotation, -{turn}, {turn});","variable.hp = math.clamp(query.target_x_rotation, -35, 35);"]+[f"variable.{n} = {tx(e)};" for n,e in motion.pre(kind)]
        vis=[{"*":True}]+[{(b+'_c' if b in motion.scales(kind) else b):tx(motion.shown(b))} for b in sorted(names[mine[0]]) if motion.shown(b)]
        client(w,kind,{l:l for l in mine},{l:l for l in mine},first,look,pre,[f"variable.{n} = 0;" for n in sorted(vars_-{'t'})],vis,all_)
    # the fireball on its way
    mine=[l for l,k in looks if k=='knight']; first=all_.index(mine[0]); anims['animation.oddblazes.shot']={"loop":True,"bones":{"shot":{"rotation":[P('pitch'),f"{P('yaw')} - query.body_y_rotation",0],"position":[0,8,0]},"whirl":{"rotation":[0,0,"query.life_time * 220"]}}}
    client(w,'shot',{l:l for l in mine},{l:l+'_shot' for l in mine},first,look,[],[],[{"*":True}],all_,'shot')
    w('bpack/animations/oddblazes.json',{"format_version":"1.8.0","animations":anims})
    w('bpack/manifest.json',{"format_version":2,"header":{"name":"New blazes and fire knights","description":"Four Burnts and four fire knights","uuid":"5b0c7e92-3f4a-4d86-a1c3-7e29d8f6b410","version":[0,1,8],"min_engine_version":[1,21,0]},"modules":[{"type":"resources","uuid":"c61d2a57-98e4-4b0f-8d3a-14f5b7a90e62","version":[0,1,8]}]})
    w('bpack/textures/textures_list.json',[f"textures/entity/blazes_{l}" for l in all_])
def client(w,name,tex,geo,first,look,pre,init,vis,all_,anim=None):
    w(f'bpack/entity/{name}.entity.json',{"format_version":"1.10.0","minecraft:client_entity":{"description":{"identifier":f"oddblazes:{name}","materials":{"default":"entity_emissive_alpha"},"textures":{l:f"textures/entity/blazes_{t}" for l,t in tex.items()},"geometry":{l:f"geometry.oddblazes.{g}" for l,g in geo.items()},
      "scripts":{"initialize":init,"pre_animation":pre,"animate":[anim] if anim else [{l:f"{look} == {all_.index(l)}"} for l in tex]},"animations":{anim:f"animation.oddblazes.{anim}"} if anim else {l:f"animation.oddblazes.{l}" for l in tex},"render_controllers":[f"controller.render.oddblazes.{name}"]}}})
    w(f'bpack/render_controllers/{name}.json',{"format_version":"1.8.0","render_controllers":{f"controller.render.oddblazes.{name}":{"arrays":{"textures":{"Array.skins":[f"Texture.{l}" for l in tex]},"geometries":{"Array.shapes":[f"Geometry.{l}" for l in geo]}},"geometry":f"Array.shapes[{look} - {first}]","materials":[{"*":"Material.default"}],"textures":[f"Array.skins[{look} - {first}]"],"part_visibility":vis}}})
