# How the blazes move, written ONCE. bedrock.py puts it in the Bedrock pack, java() writes it out as plug/src/blazes/Gait.java. Change it here only.
# Angles are as in the drawings: positive x swings a limb forward and tips a head up; front is -z, his right is +x.
# Inputs: t seconds, m moving (0-1), w angry: a Burnt's fire has climbed, a knight's sword is out (0-1), r sword raised, k a blow landing, g pointing, c the kick of firing (all 0-1),
# b how far the fireball has grown (0-1), hy/hp where he looks.
IN='t m w r k g c b hy hp'.split(); KINDS=('burnt','knight')
S=lambda q: f'math.sin({q})'
def pre(kind): # small sums used more than once
    return [('bs','math.clamp((b - 0.2) / 0.8, 0, 1)'),('ss','math.clamp(b * 5, 0, 1)')] if kind=='knight' else []
def chain(vals): # from one drawn pose to the next, each blended in by its own input
    e=f'{vals[0]:g}'; flat=True
    for n,v in vals[1:]:
        if flat and f'{v:g}'==e: continue
        e=f'(({e}) * (1 - {n}) + ({v:g}) * {n})'; flat=False
    return (0 if e=='0' else e)
def plus(e,*more): more=[x for x in more if x]; return e if not more else ' + '.join(([] if e==0 else [str(e)])+more)
def angles(kind,I): # bone -> [x,y,z, shift x,y,z]; I: the drawn poses (knight) or where each rod sits (burnt)
    A={'root':[0,0,0,0,f"2 + 1.2 * {S('t * 95')}",0]}
    if kind=='burnt':
        A['head']=[f"-6 - hp * 0.5 + 7 * w - 9 * k + {S('t * 60')} * 1.5",'0 - hy',f"{S('t * 43')} * 2",0,f"0.5 * {S('t * 80 + 40')}",'-1.2 * k']; A['jaw']=[f"3 - 14 * w - 4 * k + {S('t * 70')}",0,0]
        A['lump_0']=[0,f"{S('t * 50')} * 14",0,0,f"0.5 * {S('t * 95 + 50')}",0]; A['lump_1']=[0,f"{S('t * 61')} * -20",0,0,f"0.6 * {S('t * 95 + 90')}",0]
        A['ring_0']=[0,f"{S('t * 38')} * 17",0,0,0,0]; A['ring_1']=[0,'t * 48',0,0,-0.8,0]; A['ring_2']=[0,'t * -80',0,0,0,0]         # the top ring only sways, so no rod keeps crossing his face
        for n,(x,y,z) in I.items(): # when he is about to shoot the rings spread and the lower ends swing out
            q,i=map(int,n.split('_')[1:]); R=(x*x+z*z)**.5; s=(.24,.34,.5)[q]; A[n]=[f'{-14*z/R:.3f} * w',0,f'{14*x/R:.3f} * w',f'{x*s:.3f} * w',f"0.7 * {S(f't * 120 + {i*90+q*40}')}",f'{z*s:.3f} * w']; A['l'+n]=A[n]
        return A
    P=lambda b,i: chain([I['calm'].get(b,(0,0,0))[i]]+[(n,I[p].get(b,(0,0,0))[i]) for n,p in(('w','ready'),('r','raise'),('k','strike'),('g','point'),('c','kick'))])
    for b in('body','head','arm_r','fore_r','arm_l','fore_l','grip','sword','tail_0','tail_1','tail_2'): A[b]=[P(b,i) for i in range(3)]
    A['body'][0]=plus(A['body'][0],'-7 * m',f"{S('t * 70')} * 0.8"); A['head'][0]=plus(A['head'][0],'-0.2 * hp','3 * m'); A['head'][1]=plus(A['head'][1],'-0.6 * hy'); A['head'][2]=plus(A['head'][2],f"{S('t * 43')} * 1.2")
    A['arm_r'][0]=plus(A['arm_r'][0],'-1 * hp * g * g',f"{S('t * 75')} * 2 * (1 - g)"); A['arm_r'][1]=plus(A['arm_r'][1],'-1 * hy * g'); A['arm_l'][0]=plus(A['arm_l'][0],f"{S('t * 75 + 60')} * 2.5")
    A['head']+=[0,0.4,0]
    for i in range(3): A[f'tail_{i}'][0]=plus(A[f'tail_{i}'][0],f'{(-16,-9,-7)[i]} * m',f"{S(f't * 210 - {i*70}')} * {(3,6,9)[i]}"); A[f'tail_{i}'][2]=plus(A[f'tail_{i}'][2],f"{S(f't * 160 - {i*70}')} * {(2,5,8)[i]}")
    A['blade']=[0,0,0]; A['ball']=[0,0,0,0,'-2.5 - 1.5 * ss - 3 * bs',0]; A['spark']=list(A['ball']); A['embers']=[0,'t * 260',0,0,'-2.5 - 1.5 * ss - 3 * bs',0]   # turned about y, the way the arm points
    return A
def scales(kind): # bone -> how much bigger or smaller
    if kind=='burnt': return {}
    f=lambda q: f"1 + 0.07 * {S(q)}"; h='math.clamp(w * 3, 0.01, 1)'
    s={f'tail_{i}':[1,f(f't * 400 - {i*80}'),1] for i in range(3)}; s['sword']=[h]*3; s['blade']=[h,'math.clamp(w * 1.4 - 0.4, 0.01, 1)',f"math.clamp(w * 3, 0.01, 1) * ({f('t * 520')})"]
    s['ball']=['0.34 + 0.66 * bs']*3; s['spark']=['math.max(0.01, ss)']*3; s['embers']=[f"math.max(0.01, ss * (0.4 + 0.6 * bs) * (0.9 + 0.2 * {S('t * 300')}))"]*3; return s
def shown(n): # pieces that are only there some of the time, and when
    return {'sword':'w > 0','blade':'w > 0','ball':'b > 0.2','spark':'b > 0','embers':'b > 0'}.get(n) or ('w > 0.5' if n.startswith('lrod') else 'w <= 0.5' if n.startswith('rod') else None)
def java(looks,poses): # looks: (name, kind); poses: name -> what angles() needs
    import re
    j=lambda e: re.sub(r'(?<![\w.])(\d+)(?![\w.])',r'\1d',str(e)).replace('math.','M.')
    o=['package blazes;','import java.util.*;','/** WRITTEN BY motion.py. Do not edit: change motion.py and run build.sh. */','final class Gait {','    record In('+', '.join('double '+n for n in IN)+') {}',
       '    private static final class M { static double sin(double a) { return Math.sin(Math.toRadians(a)); } static double max(double a, double b) { return Math.max(a, b); } static double clamp(double a, double l, double h) { return Math.max(l, Math.min(h, a)); } }',
       '    /** bone -> turn x y z, shift x y z, size x y z */','    static Map<String, double[]> of(String look, In s) { return switch (look) { '+' '.join(f'case "{l}" -> {l}(s);' for l,_ in looks)+' default -> throw new IllegalArgumentException(look); }; }',
       '    static boolean shown(String n, In s) { double w = s.w, b = s.b; return switch (n.replaceAll("_.*", "")) { '+' '.join(f'case "{n}" -> {shown(n)};' for n in('sword','blade','ball','spark','embers','lrod','rod'))+' default -> true; }; }']
    for l,k in looks:
        o.append(f'    private static Map<String, double[]> {l}(In s) {{\n        double '+', '.join(f'{n} = s.{n}' for n in IN)+'; Map<String, double[]> o = new HashMap<>();'); [o.append(f'        double {n} = {j(e)};') for n,e in pre(k)]; sc=scales(k)
        for b,a in angles(k,poses[l]).items(): o.append(f'        o.put("{b}", new double[]{{{", ".join(j(q) for q in (list(a)+[0]*6)[:6]+sc.get(b,[1]*3))}}});')
        o.append('        return o;\n    }')
    return '\n'.join(o)+'\n}\n'
