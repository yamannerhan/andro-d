D='/home/claude/chars/073b2f55-10_DEDE/10_DEDE'
import sys; sys.path.insert(0,'/home/claude/work')
from cells import auto_cells
R1=[435,618,800,982,1165]; R2=[470,641,824,1000,1176]
A1=dict(zip(R1,auto_cells(D,0,198,R1,330))); A2=dict(zip(R2,auto_cells(D,196,400,R2,330)))
def c1(cx): return {'src':A1[cx],'scale':1.35,'fade':8}
def c2(cx): return {'src':A2[cx],'scale':1.35,'fade':8}
heads={'normal':c1(R1[1]),'look':c1(R1[0]),'smile':c1(R1[2]),'laugh':c1(R1[3]),'side':c1(R1[4]),'think':c2(R2[0]),'talk':c2(R2[1]),
 'surprise':c2(R2[2]),'calm':c2(R2[3])}
HEAD=[(0,0),(245,0),(245,150),(225,185),(190,198),(140,201),(100,193),(70,176),(45,150),(30,100),(0,100)]
sprites={'body':{'src':(0,0,385,592),'erase':[HEAD]}}
sprites.update({'head_'+k:v for k,v in heads.items()})
pivots={'body':'bottom'}; pivots.update({'head_'+k:('bottom',0,-6) for k in heads})
SPEC={'id':'dede','dir':D,'unit':1,'model':'x4plus','sprites':sprites,'pivots':pivots,'faces':{'head_normal':{'mouths':{'a':(44,352,374,128,5),'e':(45,352,372,135,5),'o':(47,354,374,95,5),'s':(43,352,372,125,5)}}},
 'rig':{'w':460,'h':620,
  'nodes':[{'id':'body','role':'torso','img':'body','at':[215,612]},
           {'id':'head','role':'head','img':'head_normal','parent':'body','at':['@',150,198]}],
  'draw':['head','body'],
  'heads':{k:'head_'+k for k in heads},'hands':{},'poses':[],
  'bubbles':{},'gestures':[],'quirk':'dede'}}
