D='/home/claude/chars/0505381a-05_DELI_HUNILI/05_DELI_HUNILI'
R1=[382,521,652,782,917,1052,1186]; R2=[405,536,667,798,928,1059,1190]
def cell(cx,row): return {'src':(cx-76,0 if row==1 else 150,152,160 if row==1 else 162),'scale':2.1,'lo':60,'fade':34}
heads={'normal':cell(R1[5],1),'laugh':cell(R2[1],2),'biglaugh':cell(R2[0],2),'smile':cell(R2[2],2),'surprise':cell(R1[3],1),
 'look':cell(R1[4],1),'tongue':cell(R1[6],1),'wink':cell(R2[3],2),'love':cell(R2[4],2),'crazy':cell(R2[5],2),'dizzy':cell(R2[6],2)}
poses={'pose_point':113,'pose_lab':111,'pose_mega':108,'pose_read':114,'pose_dance':115,'pose_shock':112,'pose_laptop':117,'pose_wave':110}
sprites={'body':{'src':(38,352,262,412),'lo':60},'b_zzz':{'src':128,'scale':2},'b_excl':{'src':132,'scale':2},'b_q':{'src':129,'scale':2},
 'b_idea':{'src':124,'scale':2},'b_dots':{'src':125,'scale':2},'b_zap':{'src':134,'scale':2}}
sprites.update({'head_'+k:v for k,v in heads.items()})
sprites.update({k:{'src':v,'scale':3.7} for k,v in poses.items()})
pivots={'body':'bottom'}; pivots.update({'head_'+k:('bottom',0,-80) for k in heads})
SPEC={'id':'deli','dir':D,'unit':1,'model':'x4plus','sprites':sprites,'pivots':pivots,'faces':{'head_normal':{'mouths':{'a':(29,322,386,128,4),'e':(32,322,384,136,4),'o':(38,322,388,82,4),'s':(33,322,382,128,4)}}},
 'rig':{'w':560,'h':800,
  'nodes':[{'id':'body','role':'torso','img':'body','at':[280,790]},
           {'id':'head','role':'head','img':'head_normal','parent':'body','at':[140,-30]}],
  'draw':['body','head'],
  'heads':{k:'head_'+k for k in heads},'hands':{},
  'poses':[{'img':k,'at':[280,790],'tag':k} for k in poses],
  'bubbles':{'zzz':'b_zzz','excl':'b_excl','q':'b_q','idea':'b_idea','dots':'b_dots'},'bubbleAt':[450,90],
  'gestures':[],'quirk':'deli'}}
