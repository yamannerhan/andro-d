D='/home/claude/chars/57e011d4-03_FALCI_MAVILI/03_FALCI_MAVILI'
import sys; sys.path.insert(0,'/home/claude/work')
from cells import auto_cells
R1=[312,437,550,669,787,906,1037,1181]; R2=[331,456,575,694,819,937,1062,1181]
A1=dict(zip(R1,auto_cells(D,0,150,R1,250))); A2=dict(zip(R2,auto_cells(D,148,302,R2,250)))
def c1(cx): return {'src':A1[cx],'scale':1.55,'fade':8}
def c2(cx): return {'src':A2[cx],'scale':1.55,'fade':8}
heads={'normal':c1(R1[0]),'look':c1(R1[1]),'smug':c1(R1[2]),'laugh':c1(R1[3]),'biglaugh':c1(R1[4]),'surprise':c1(R1[5]),'calm':c1(R1[6]),'serious':c1(R1[7]),
 'annoyed':c2(R2[0]),'smile':c2(R2[1]),'cry':c2(R2[3]),'love':c2(R2[4]),'cool':c2(R2[5]),'think':c2(R2[6])}
P=[62,262,400,519,650,775,919,1062]
PA=dict(zip(P,auto_cells(D,925,1122,P,0,1130)))
poses={'pose_point':PA[62],'pose_open':PA[262],'pose_tea':PA[775],'pose_book':PA[919]}
HEAD=[(0,0),(260,0),(260,175),(228,205),(185,214),(130,218),(80,214),(40,215),(20,190),(0,170)]
sprites={'body':{'src':(0,0,310,872),'erase':[HEAD]}}
sprites.update({'head_'+k:v for k,v in heads.items()})
sprites.update({k:{'src':v,'scale':3.2,'fade':8} for k,v in poses.items()})
pivots={'body':'bottom'}; pivots.update({'head_'+k:('bottom',0,-4) for k in heads})
SPEC={'id':'falci','dir':D,'unit':1,'model':'x4plus','sprites':sprites,'pivots':pivots,'faces':{'head_normal':{'mouths':{'a':(25,276,320,85,3),'e':(27,276,318,95,3),'o':(29,277,320,62,3),'s':(26,276,318,88,3)},'blink':(20,[('L',205,227,92,3),('R',300,222,76,3)])}},
 'rig':{'w':560,'h':900,
  'nodes':[{'id':'body','role':'torso','img':'body','at':[270,890]},
           {'id':'head','role':'head','img':'head_normal','parent':'body','at':['@',125,232]}],
  'draw':['head','body'],
  'heads':{k:'head_'+k for k in heads},'hands':{},
  'poses':[{'img':k,'at':[280,890],'tag':k} for k in poses],
  'bubbles':{},'gestures':[],'quirk':'falci'}}
