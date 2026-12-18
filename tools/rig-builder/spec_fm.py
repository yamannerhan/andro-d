D='/home/claude/chars/9c15444b-02_ERO_FM/02_ERO_FM'
R1=[255,395,525,660,790,925,1060,1195]; R2=[270,395,530,660,795,925,1060,1195]
import sys; sys.path.insert(0,'/home/claude/work')
from cells import auto_cells
A1=dict(zip(R1,auto_cells(D,0,141,R1,195))); A2=dict(zip(R2,auto_cells(D,141,282,R2,195)))
def c1(cx): return {'src':A1[cx],'scale':1.8,'fade':8}
def c2(cx): return {'src':A2[cx],'scale':1.8,'fade':8}
heads={'normal':c1(R1[1]),'serious':c1(R1[7]),'look':c2(R2[0]),'side':c1(R1[0]),'smug':c2(R2[1]),'laugh':c1(R1[2]),'biglaugh':c1(R1[3]),'wink':c2(R2[3]),
 'annoyed':c1(R1[4]),'angry':c1(R1[5]),'surprise':c2(R2[5]),'shock':c1(R1[6]),'think':c2(R2[6]),'sad':c2(R2[7])}
poses={}
def pc(cx): return {'src':(cx-90,876,180,224),'scale':2.7,'fade':26}
poses={'pose_point':pc(262),'pose_smug':pc(410),'pose_think':pc(550),'pose_laugh':pc(700),'pose_listen':pc(840),'pose_mic':pc(1000)}
HEAD=[(0,0),(205,0),(205,150),(186,214),(150,224),(110,226),(60,222),(38,212),(22,165),(0,150)]
sprites={'body':{'src':(0,0,250,1012),'erase':[HEAD]}}
sprites.update({'head_'+k:v for k,v in heads.items()}); sprites.update(poses)
pivots={'body':'bottom'}; pivots.update({'head_'+k:('bottom',0,-6) for k in heads})
SPEC={'id':'fm','dir':D,'unit':1,'model':'x4plus','sprites':sprites,'pivots':pivots,'faces':{'head_normal':{'mouths':{'a':(26,366,302,130,10),'e':(23,366,300,135,10),'o':(21,368,302,80,10),'s':(22,366,300,125,10)},'blink':(16,[('L',235,207,100,14),('R',362,168,88,14)])}},
 'rig':{'w':520,'h':1040,
  'nodes':[{'id':'body','role':'torso','img':'body','at':[230,1030]},
           {'id':'head','role':'head','img':'head_normal','parent':'body','at':['@',104,222]}],
  'draw':['head','body'],
  'heads':{k:'head_'+k for k in heads},'hands':{},
  'poses':[{'img':k,'at':[260,1030],'tag':k} for k in poses],
  'bubbles':{},'gestures':[],'quirk':'fm'}}
