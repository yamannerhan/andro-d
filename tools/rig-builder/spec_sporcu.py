D='/home/claude/chars/09_SPORCU/09_SPORCU'
import sys; sys.path.insert(0,'/home/claude/work')
from cells import auto_cells
R1=[319,456,606,750,894,1037,1181]; R2=[362,500,638,787,925,1062,1200]
A1=dict(zip(R1,auto_cells(D,0,176,R1,235))); A2=dict(zip(R2,auto_cells(D,174,348,R2,235)))
def c1(cx): return {'src':A1[cx],'scale':1.22,'fade':8}
def c2(cx): return {'src':A2[cx],'scale':1.22,'fade':8}
heads={'normal':{'src':(48,0,174,180),'erase':[[(48,150),(92,163),(100,180),(48,180)],[(222,150),(182,163),(176,180),(222,180)]]},
 'serious':c1(R1[1]),'surprise':c1(R1[2]),'talk':c1(R1[3]),'laugh':c1(R1[4]),'biglaugh':c1(R1[5]),'annoyed':c1(R1[6]),
 'angry':c2(R2[0]),'think':c2(R2[1]),'look':c2(R2[3]),'wink':c2(R2[4]),'shock':c2(R2[5])}
P=[56,169,275,387,494,600,719,844,962,1075,1187]
PA=dict(zip(P,auto_cells(D,1012,1254,P,0)))
poses={'pose_arms':PA[56],'pose_point':PA[169],'pose_hips':PA[275],'pose_crouch':PA[387],'pose_whistle':PA[494],'pose_ball':PA[844],'pose_flex':PA[962],'pose_cheer':PA[1075]}
HEAD=[(0,0),(240,0),(240,150),(205,165),(185,178),(150,182),(120,182),(95,175),(70,160),(0,150)]
sprites={'body':{'src':(0,0,300,662),'erase':[HEAD]}}
sprites.update({'head_'+k:v for k,v in heads.items()})
sprites.update({k:{'src':v,'scale':2.6,'fade':8} for k,v in poses.items()})
pivots={'body':'bottom','head_normal':'bottom'}; pivots.update({'head_'+k:('bottom',0,-4) for k in heads if k!='normal'})
SPEC={'id':'sporcu','dir':D,'unit':1,'model':'x4plus','sprites':sprites,'pivots':pivots,'faces':{'head_normal':{'mouths':{'a':(35,192,288,80,0),'e':(36,192,287,84,0),'o':(34,193,288,62,0),'s':(33,192,287,78,0)}}},
 'rig':{'w':460,'h':690,
  'nodes':[{'id':'body','role':'torso','img':'body','at':[225,680]},
           {'id':'head','role':'head','img':'head_normal','parent':'body','at':['@',135,178]}],
  'draw':['head','body'],
  'heads':{k:'head_'+k for k in heads},'hands':{},
  'poses':[{'img':k,'at':[230,680],'tag':k} for k in poses],
  'bubbles':{},'gestures':[],'quirk':'sporcu'}}
