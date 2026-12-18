D='/home/claude/chars/651852ed-07_DOKTOR/07_DOKTOR'
R1=[380,510,640,765,900,1015,1155]; R2=[415,522,610,690,790,890,990,1095,1195]
def c1(cx): return {'src':(cx-68,0,136,142),'scale':2.1,'fade':14}
def c2(cx): return {'src':(cx-52,140,104,145),'scale':2.35,'fade':10}
heads={'normal':c1(R1[0]),'smile':c1(R1[1]),'laugh':c1(R1[2]),'biglaugh':c1(R1[3]),'surprise':c1(R1[4]),'annoyed':c1(R1[5]),
 'think':c2(R2[5]),'glasses':c2(R2[1]),'mask':c2(R2[2]),'cap':c2(R2[3]),'shock':c2(R2[4]),'cry':c2(R2[6]),'love':c2(R2[7]),'sad':c2(R2[8])}
poses={'pose_clip':109,'pose_syringe':110,'pose_xray':118,'pose_scope':114,'pose_tripod':115,'pose_book':113,'pose_flask':112}
HEAD=[(0,0),(330,0),(330,138),(290,158),(286,212),(258,240),(222,258),(150,262),(105,248),(80,218),(62,165),(30,125),(0,112)]
sprites={'body':{'src':(0,0,378,722),'erase':[HEAD]},'b_dots':{'src':138,'scale':2},'b_excl':{'src':134,'scale':2},'b_q':{'src':135,'scale':2},'b_idea':{'src':133,'scale':2}}
sprites.update({'head_'+k:v for k,v in heads.items()})
sprites.update({k:{'src':v,'scale':4.0} for k,v in poses.items()})
pivots={'body':'bottom'}; pivots.update({'head_'+k:('bottom',0,-20) for k in heads})
SPEC={'id':'doktor','dir':D,'unit':1,'model':'x4plus','sprites':sprites,'pivots':pivots,'faces':{'head_normal':{'mouths':{'a':(36,268,446,215,0),'e':(45,268,444,215,0),'o':(41,268,446,170,0),'s':(46,268,444,200,0)},'key':(30,18),'blink':(30,[(30,125,266,192,0),(31,395,268,192,0)])}},
 'rig':{'w':520,'h':760,
  'nodes':[{'id':'body','role':'torso','img':'body','at':[250,750]},
           {'id':'head','role':'head','img':'head_normal','parent':'body','at':['@',190,262]}],
  'draw':['head','body'],
  'heads':{k:'head_'+k for k in heads},'hands':{},
  'poses':[{'img':k,'at':[260,750],'tag':k} for k in poses],
  'bubbles':{'dots':'b_dots','excl':'b_excl','q':'b_q','idea':'b_idea'},'bubbleAt':[420,90],
  'gestures':[],'quirk':'doktor'}}
