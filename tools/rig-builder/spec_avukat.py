D='/home/claude/chars/a10fb43d-08_AVUKAT/08_AVUKAT'
heads={'normal':5,'smile':3,'laugh':4,'biglaugh':14,'surprise':8,'shock':10,'angry':9,'annoyed':15,'think':6,'wink':13,'smug':11}
hands={'open':81,'point':84,'fist':89,'victory':86,'ok':88,'pen':82}
sprites={'legs':99,'torso':53,'armR':69,'armL':69,'pose_chair':78,'b_dots':68,'b_excl':77,'b_q':79,'b_idea':102}
sprites.update({'head_'+k:v for k,v in heads.items()})
for k,v in hands.items(): sprites['hR_'+k]=v; sprites['hL_'+k]=v
flip=['armL']+['hL_'+k for k in hands]
pivots={'legs':'bottom','torso':'bottom','armR':'top','armL':'top','armR#end':'bottom','armL#end':'bottom'}
pivots.update({'head_'+k:'bottom' for k in heads})
pivots.update({p+k:'bottom' for k in hands for p in ('hR_','hL_')})
SPEC={'id':'avukat','dir':D,'model':'anime6b','sprites':sprites,'flip':flip,'pivots':pivots,
 'faces':{'head_normal':{'mouths':{'a':(37,452,458,118,8),'e':(38,452,458,112,8),'o':(36,452,460,92,8),'s':(39,452,458,100,8)},
                         'blink':(20,[('L',340,352,105,-6),('R',478,335,82,-8)])}},
 'rig':{'w':600,'h':920,
  'nodes':[
   {'id':'legs','role':'legs','img':'legs','at':[300,900]},
   {'id':'torso','role':'torso','img':'torso','at':[300,620]},
   {'id':'armL','role':'armL','img':'armL','parent':'torso','at':[50,56]},
   {'id':'handL','role':'handL','img':'hL_open','parent':'armL','at':['armL#end',0,-6],'rot':180,'scale':0.72},
   {'id':'armR','role':'armR','img':'armR','parent':'torso','at':[224,56]},
   {'id':'handR','role':'handR','img':'hR_open','parent':'armR','at':['armR#end',0,-6],'rot':180,'scale':0.72},
   {'id':'head','role':'head','img':'head_normal','parent':'torso','at':[136,48]}],
  'draw':['legs','torso','head','armL','handL','armR','handR'],
  'heads':{k:'head_'+k for k in heads},
  'hands':{'L':{k:'hL_'+k for k in hands},'R':{k:'hR_'+k for k in hands}},
  'poses':[{'img':'pose_chair','at':[300,900],'tag':'rest'}],
  'bubbles':{'dots':'b_dots','excl':'b_excl','q':'b_q','idea':'b_idea'},'bubbleAt':[470,130],
  'gestures':['point','open','fist','point','open'],'quirk':'avukat'}}
