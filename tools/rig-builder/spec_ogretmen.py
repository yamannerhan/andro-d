D='/home/claude/chars/e535828d-06_DIL_HOCASI/06_DIL_HOCASI'
X=[369,506,644,781,912,1050,1181]
def c1(cx): return {'src':(cx-66,0,146,166),'scale':2.1,'fade':12}
def c2(cx): return {'src':(cx-66,163,146,168),'scale':2.1,'fade':12}
heads={'normal':c2(X[0]),'smile':c1(X[0]),'laugh':c1(X[1]),'biglaugh':c1(X[2]),'surprise':c1(X[4]),'annoyed':c1(X[5]),'sad':c1(X[6]),
 'wink':c2(X[1]),'think':c2(X[6]),'tongue':c2(X[5]),'look':{'src':27,'scale':2.35},'smug':{'src':23,'scale':2.35}}
HEAD=[(0,0),(305,0),(305,240),(275,262),(250,285),(200,296),(150,293),(100,281),(70,260),(40,240),(0,240)]
sprites={'body':{'src':(0,0,305,780),'erase':[HEAD]},'gum1':{'src':83,'scale':1.6},'gum2':{'src':80,'scale':1.6},'gum3':{'src':74,'scale':1.6},'gum_pop':{'src':84,'scale':1.3}}
sprites.update({'head_'+k:v for k,v in heads.items()})
pivots={'body':'bottom'}; pivots.update({'head_'+k:('bottom',0,-14) for k in heads})
SPEC={'id':'ogretmen','dir':D,'unit':1,'model':'x4plus','sprites':sprites,'pivots':pivots,'faces':{'head_normal':{'mouths':{'a':(17,386,452,200,-3),'e':(16,386,450,205,-3),'o':(18,388,452,120,-3),'s':(20,386,450,190,-3)},'blink':(11,[('L',255,238,128,-3),('R',425,231,108,-3)])}},
 'rig':{'w':440,'h':800,
  'nodes':[{'id':'body','role':'torso','img':'body','at':[220,790]},
           {'id':'head','role':'head','img':'head_normal','parent':'body','at':['@',172,292]}],
  'draw':['head','body'],
  'heads':{k:'head_'+k for k in heads},'hands':{},'poses':[],
  'bubbles':{},'gum':{'imgs':['gum1','gum2','gum3','gum_pop'],'at':[218,232]},
  'gestures':[],'quirk':'ogretmen'}}
