D='/home/claude/chars/8e0db7b1-01_DIYETISYEN/01_DIYETISYEN'
import sys; sys.path.insert(0,'/home/claude/work')
from cells import auto_cells
R=[281,419,550,681,812,938,1069,1194]
A1=dict(zip(R,auto_cells(D,0,160,R,215))); A2=dict(zip(R,auto_cells(D,158,320,R,215)))
def c1(cx): return {'src':A1[cx],'scale':1.5,'fade':8}
def c2(cx): return {'src':A2[cx],'scale':1.5,'fade':8}
heads={'normal':c1(R[0]),'smile':c1(R[1]),'laugh':c1(R[2]),'biglaugh':c1(R[3]),'surprise':c1(R[4]),'annoyed':c1(R[5]),'wink':c1(R[6]),
 'look':c1(R[7]),'think':c2(R[3]),'love':c2(R[4]),'sad':c2(R[5]),'smug':c2(R[7])}
P=[262,412,575,725,887,1012,1169]
PA=dict(zip(P,auto_cells(D,946,1118,P,150)))
poses={'pose_point':{'src':PA[262],'scale':2.9,'fade':10},'pose_tomato':{'src':PA[412],'scale':2.9,'fade':10},'pose_salad':{'src':PA[575],'scale':2.9,'fade':10},
 'pose_list':{'src':PA[725],'scale':2.9,'fade':10},'pose_think':{'src':PA[887],'scale':2.9,'fade':10},'pose_ok':{'src':PA[1169],'scale':2.9,'fade':10}}
HEAD=[(0,0),(240,0),(240,170),(205,195),(170,214),(140,218),(110,212),(75,195),(40,170),(0,150)]
sprites={'body':{'src':(0,0,250,900),'erase':[HEAD]}}
sprites.update({'head_'+k:v for k,v in heads.items()}); sprites.update(poses)
pivots={'body':'bottom'}; pivots.update({'head_'+k:('bottom',0,-6) for k in heads})
SPEC={'id':'diyetisyen','dir':D,'unit':1,'model':'x4plus','sprites':sprites,'pivots':pivots,'faces':{'head_normal':{'mouths':{'a':(26,250,366,118,4),'e':(27,250,364,122,4),'o':(29,252,366,80,4),'s':(30,250,364,112,4)},'blink':(22,[('L',180,242,92,4),('R',295,234,86,4)])}},
 'rig':{'w':520,'h':930,
  'nodes':[{'id':'body','role':'torso','img':'body','at':[250,920]},
           {'id':'head','role':'head','img':'head_normal','parent':'body','at':['@',140,216]}],
  'draw':['head','body'],
  'heads':{k:'head_'+k for k in heads},'hands':{},
  'poses':[{'img':k,'at':[260,920],'tag':k} for k in poses],
  'bubbles':{},'gestures':[],'quirk':'diyetisyen'}}
