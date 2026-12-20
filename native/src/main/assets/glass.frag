precision highp float;
varying vec3 p,n,eye;
varying float mat;
uniform vec3 gravity;
uniform vec4 state;
float hash(vec3 x){
 x=fract(x*.1031);x+=dot(x,x.yzx+33.33);
 return fract((x.x+x.y)*x.z);
}
void main(){
 vec3 N=normalize(n+vec3(.00001)),V=normalize(eye);
 vec3 L=normalize(vec3(-.5,.72,.65));
 float shade=max(0.,dot(N,L));
 vec3 R=reflect(-V,N);
 float rim=pow(1.-abs(dot(N,V)),3.);
 float glint=pow(max(0.,dot(R,L)),22.)+pow(max(0.,dot(R,normalize(vec3(.84,.24,.58)))),40.);
 float bar=exp(-65.*abs(R.x+.57))+.72*exp(-43.*abs(R.x-.78));
 if(mat<1.5){
  float patina=hash(floor(p*235.));
  float stain=sin(p.x*17.+sin(p.z*26.))*sin(p.y*31.+p.z*15.);
  float worn=smoothstep(.18,.91,abs(N.y));
  vec3 gold=mix(vec3(.18,.119,.071),vec3(.65,.455,.258),.27+.58*shade+.07*R.y);
  gold+=vec3(.95,.78,.54)*(.16*glint+.19*bar+.14*rim+.16*(patina-.5)+.07*stain+.057*worn);
  float tarnish=smoothstep(.39,.96,stain+.22*patina);
  gold=mix(gold,vec3(.16,.211,.163),tarnish*.38);
  if(mat>.5)gold*=.49;
  gl_FragColor=vec4(gold,1.);
 }else if(mat<4.5){
  float side=p.y>0.?state.x:state.y;
  float rad=.014+.34*sin(abs(p.y)*2.72);
  if(mat<2.5){
   if(dot(p,gravity)<side)discard;
  }else{
   if(length(p.xz)>rad||abs(p.y)>.81)discard;
   if(mat>3.8){
    if(state.w==0.||p.y*state.w<0.||dot(p,gravity)>side)discard;
   }else if((mat<3.25)!=(p.y>0.))discard;
  }
  float noise=hash(floor(p*360.));
  float light=.68+.28*shade+.23*(noise-.5);
  if(mat>2.5)light=1.02+.17*(noise-.5)-.21*length(p.xz);
  gl_FragColor=vec4(vec3(.89,.702,.472)*light,1.);
 }else{
  float a=clamp(.032+.32*rim+.25*glint+.22*bar,0.,.84);
  gl_FragColor=vec4(vec3(.92,.96,1.)*a,a);
 }
}
