precision highp float;
attribute vec3 pos,normal;
attribute float kind;
uniform mat3 model;
uniform vec3 gravity;
uniform vec4 state; // upper and lower fill planes, phase and flow sign
uniform vec2 fit;
varying vec3 p,n,eye;
varying float mat;
void main(){
 mat=kind;p=pos;n=model*normal;
 if(kind==3.){
  vec3 u=normalize(cross(gravity,abs(gravity.x)<.85?vec3(1,0,0):vec3(0,0,1)));
  p=gravity*(pos.z>0.?state.x:state.y)+pos.x*u+pos.y*cross(gravity,u);
  n=-model*gravity;
  mat=pos.z>0.?3.:3.5;
 }
 if(kind==4.){
  float f=fract(state.z+pos.z/46.);
  p=gravity*(.83*f*f)+vec3(.003*sin(pos.z*3.),0.,.003*cos(pos.z));
 }
 vec3 v=model*p;
 eye=vec3(0.,0.,5.)-v;
 float w=1.-v.z*.2;
 gl_Position=vec4(v.xy*fit,-v.z*.45,w);
 if(kind==4.)gl_Position.xy+=pos.xy*.005*fit;
}
