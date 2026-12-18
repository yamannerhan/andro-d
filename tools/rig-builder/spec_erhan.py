D='/home/claude/chars/d2aa2545-04_ERHAN/04_ERHAN'
import sys; sys.path.insert(0,'/home/claude/work')
from cells import auto_cells
R=[324,459,594,729,865,994,1118,1215]
A1=dict(zip(R,auto_cells(D,0,150,R,255))); A2=dict(zip(R,auto_cells(D,148,300,R,255)))
def c1(cx): return {'src':A1[cx],'scale':1.8,'fade':8}
def c2(cx): return {'src':A2[cx],'scale':1.8,'fade':8}
heads={'normal':c2(R[1]),'serious':c1(R[6]),'smug':c1(R[0]),'laugh':c1(R[1]),'biglaugh':c1(R[2]),'wink':c1(R[3]),'surprise':c1(R[4]),'shock':c1(R[5]),
 'smile':c2(R[1]),'cry':c2(R[2]),'love':c2(R[3]),'cool':c2(R[4]),'look':c2(R[5]),'calm':c2(R[6])}
poses={'pose_wide':{'src':76,'scale':3.4},'pose_dog':{'src':77,'scale':3.4},'pose_phone':{'src':74,'scale':3.4},'pose_tea':{'src':75,'scale':3.4},'pose_mirror':{'src':72,'scale':3.4}}
HEAD=[(0,0),(240,0),(240,170),(215,200),(200,232),(160,242),(120,242),(95,226),(60,200),(20,190),(0,150)]
sprites={'body':{'src':(0,0,330,932),'erase':[HEAD]}}
sprites.update({'head_'+k:v for k,v in heads.items()}); sprites.update(poses)
pivots={'body':'bottom'}; pivots.update({'head_'+k:('bottom',0,-4) for k in heads})
SPEC={'id':'erhan','dir':D,'unit':1,'model':'x4plus','sprites':sprites,'pivots':pivots,'faces':{'head_normal':{'mouths':{'a':(26,338,438,118,4),'e':(27,338,436,122,4),'o':(30,340,438,80,4),'s':(28,338,436,112,4)},'blink':(12,[('L',255,288,104,2),('R',382,288,86,2)])}},
 'rig':{'w':560,'h':960,
  'nodes':[{'id':'body','role':'torso','img':'body','at':[270,950]},
           {'id':'head','role':'head','img':'head_normal','parent':'body','at':['@',150,246]}],
  'draw':['head','body'],
  'heads':{k:'head_'+k for k in heads},'hands':{},
  'poses':[{'img':k,'at':[280,950],'tag':k} for k in poses],
  'bubbles':{},'gestures':[],'quirk':'erhan'}}
