package app.q04ti.shelf.compose

import android.graphics.*
import android.opengl.EGL14.*
import android.opengl.GLES20.*
import android.os.*
import android.view.TextureView
import java.nio.*
import kotlin.math.*

// Reuse five meshes. Only the top resting sheets and the moving sheets
// are exposed. At the cycle boundary the same faces meet at the same angle.
internal fun openingStack(phases:FloatArray,flip:Float,cycle:Float):Int{
 var resting=-1
 var landed=-1
 val extended=flip+cycle*EXTRA_TURNS
 for(j in 0 until (if(cycle>0f)10 else 5)){
  val i=j%5
  val phase=OpeningLeaves.phase(i,if(j<5)extended else extended-EXTRA_TURNS)
  if(phase>=1f)landed=i
  if(phase<=0f && resting<0)resting=i
  if(j<5 || phase>0f || resting==i && landed!=i)phases[i]=phase
 }
 return (landed+1)*10+resting+1
}

internal class IntroView(context:android.content.Context,val book:OpeningBook,
 val ready:()->Unit,val failed:()->Unit):TextureView(context),TextureView.SurfaceTextureListener {
 private val worker=HandlerThread("Readvyn binding").apply{start()}
 private val queue=Handler(worker.looper)
 private var renderer:IntroGpu?=null
 @Volatile private var clock=0f
 @Volatile private var stopped=false
 private var painted=false
 init{isOpaque=false;surfaceTextureListener=this}
 private val draw=Runnable{
  if(!stopped)try{renderer?.frame(clock,book)}catch(e:Exception){errorFrame(e)}
 }
 private fun errorFrame(e:Exception){
  android.util.Log.e("ReadvynIntro","Failed to render",e)
  post{if(!stopped)failed()}
 }
 fun seek(t:Float){if(clock==t)return;clock=t;queue.removeCallbacks(draw);queue.post(draw)}
 override fun onSurfaceTextureAvailable(tex:SurfaceTexture,w:Int,h:Int){
  queue.post{try{
   val gpu=IntroGpu()
   renderer=gpu
   gpu.start(tex,book)
   gpu.resize(w,h)
   gpu.frame(clock,book)
  }catch(e:Exception){errorFrame(e)}}
 }
 override fun onSurfaceTextureUpdated(tex:SurfaceTexture){
  if(!painted){painted=true;ready()}
 }
 override fun onSurfaceTextureSizeChanged(tex:SurfaceTexture,w:Int,h:Int){
  queue.post{renderer?.resize(w,h)}
  queue.post(draw)
 }
 override fun onSurfaceTextureDestroyed(tex:SurfaceTexture):Boolean{
  return !queue.post{renderer?.close();renderer=null;tex.release()}
 }
 override fun onDetachedFromWindow(){stopped=true;super.onDetachedFromWindow();worker.quitSafely()}
}

private class IntroGpu {
 private val display=eglGetDisplay(EGL_DEFAULT_DISPLAY)
 private var ctx=EGL_NO_CONTEXT
 private var surface=EGL_NO_SURFACE
 private val textures=IntArray(16)
 private var camera=0
 private var kind=0
 private var aspect=1f
 private val points=ByteBuffer.allocateDirect(32768*4).order(ByteOrder.nativeOrder()).asFloatBuffer()
 private val angles=FloatArray(33)
 private val twist=FloatArray(33)
 private val phases=FloatArray(5)
 private val shadows=FloatArray(24)
 private var shadowLoc=0
 fun close(){
  eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT)
  if(surface!=EGL_NO_SURFACE)eglDestroySurface(display,surface)
  if(ctx!=EGL_NO_CONTEXT)eglDestroyContext(display,ctx)
  eglReleaseThread();eglTerminate(display)
 }
 fun resize(w:Int,h:Int){viewportW=w;viewportH=h;aspect=w.toFloat()/h;glViewport(0,0,w,h)}
 fun start(tex:SurfaceTexture,book:OpeningBook){
  check(eglInitialize(display,null,0,null,0))
  val cfg=arrayOfNulls<android.opengl.EGLConfig>(1)
  val attrs=intArrayOf(EGL_SURFACE_TYPE,EGL_WINDOW_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_DEPTH_SIZE,16,EGL_NONE)
  check(eglChooseConfig(display,attrs,0,cfg,0,1,IntArray(1),0)&&cfg[0]!=null)
  ctx=eglCreateContext(display,cfg[0],EGL_NO_CONTEXT,intArrayOf(EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE),0)
  surface=eglCreateWindowSurface(display,cfg[0],tex,intArrayOf(EGL_NONE),0)
  check(eglMakeCurrent(display,surface,surface,ctx))
  val program=glCreateProgram()
  val status=IntArray(1)
  fun shader(type:Int,code:String){
   val id=glCreateShader(type);glShaderSource(id,code);glCompileShader(id)
   glGetShaderiv(id,GL_COMPILE_STATUS,status,0);check(status[0]!=0){glGetShaderInfoLog(id)}
   glAttachShader(program,id);glDeleteShader(id)
  }
  shader(GL_VERTEX_SHADER,"""
   attribute vec3 pos,normal;
   attribute vec2 uv;
   uniform vec4 cam;
   uniform vec4 room;
   uniform mediump vec3 flight;
   varying vec2 st;
   varying vec3 n,p;
   void main(){
    st=uv;p=pos;
    if(room.z>0.){
     vec2 screen=room.xy+pos.xy*room.z;

     float k=room.w*.205;
     float lens=1.-pos.z*k;
     vec2 parallax=vec2(.125,-.082)*pos.z*room.w;
     gl_Position=vec4((screen*2.-1.)*vec2(1.,-1.)+parallax,-pos.z,lens);
     n=normal;return;
    }
    float c=cos(cam.z),s=sin(cam.z),d=cos(cam.w),f=sin(cam.w);
    mat3 rot=mat3(c,-s*f,-s*d,0.,d,-f,s,c*f,c*d);
    vec3 q=rot*pos;
    n=rot*normal;
    float lens=1.-q.z*.205;
    gl_Position=vec4(q.x*cam.x,q.y*cam.y,-q.z*.55,lens);
   }
  """)
  shader(GL_FRAGMENT_SHADER,"""
   precision mediump float;
   varying vec2 st;
   varying vec3 n,p;
   uniform float kind;
   uniform vec4 shade[6];
   uniform vec3 flight;
   uniform float binding;
   uniform highp vec4 cam;
   uniform sampler2D art;
   void main(){
    if(kind==23.){
     vec2 d=(st-.5)*2.;
     float a=.533*(1.-min(1.,length(d)*n.x))*(1.-smoothstep(.87,1.,dot(d,d)));
     gl_FragColor=vec4(0.,0.,0.,a);return;
    }
    if(kind>=20.){
     vec4 tex=texture2D(art,st);
     if(tex.a<.015)discard;
     float lighting=mix(n.x,1.,smoothstep(.64,1.,flight.x));
     if(kind==22.){
      float lines=.025*sin(st.x*550.);
      tex=vec4(vec3(.74,.66,.52)+lines,1.);
     }
     float penumbra=0.;
     for(int i=3;i<5;i++){
      vec2 tip=mix(shade[i].xy,shade[i].zw,clamp(p.y,0.,1.));
      float h=tip.y;
      float r=.028+.26*max(0.,h);
      penumbra+=.31*smoothstep(0.,.16,h)*(1.-smoothstep(tip.x+.35*h-r,tip.x+.35*h+r,p.x));
     }
     gl_FragColor=vec4(tex.rgb*lighting*(1.-penumbra),tex.a);return;
    }
    if(kind==8.){
     float r=length((st-.5)*vec2(3.5,4.));
     float a=exp(-r*r);
     float base=.5-.885*cam.y*.5;
     float shadow=exp(-pow(abs(st.x-.5)*4.7,2.)-pow(abs(st.y-base)*36.,2.));
     gl_FragColor=vec4((vec3(.064)+vec3(.16,.145,.12)*a)*(1.-.87*shadow),1.);return;
    }
    vec3 N=normalize(n);
    vec3 L=normalize(vec3(-.45,.58,.85));
    vec3 b=texture2D(art,st).rgb;
    float diff=.58+.53*max(0.,dot(L,N));
    float spec=max(0.,dot(N,normalize(L+vec3(0.,0.,1.))));
    if(kind==1.){
     float foil=smoothstep(.38,.72,b.r);
     vec2 relief=vec2(texture2D(art,st+vec2(.0015,0.)).r,texture2D(art,st+vec2(0.,.001)).r)-b.rr;
     float glint=max(0.,dot(normalize(N+vec3(relief*.42,0.)),normalize(L+vec3(0.,0.,1.))));
     float weave=.012*sin(st.x*1190.)*sin(st.y*1740.);
     b+=weave*(1.-foil);
     b=b*diff+vec3(.96,.98,1.)*foil*(.075+.36*pow(glint,23.))+.055*pow(spec,9.);
    }else if(kind==2.){
     b=vec3(.115,.12,.13)*diff+.08*pow(spec,14.);
    }else if(kind==3.){
     if(st.y>.886+abs(st.x-.5)*.228)discard;
     b=vec3(.48,.066,.106)*(.64+.36*sin(st.x*3.14159))*diff;
    }else{
     float occlusion=1.-.30*exp(-abs(p.x+binding)*21.);
     if(kind==4.)occlusion=1.;
     for(int i=0;i<6;i++){
      vec2 tip=mix(shade[i].xy,shade[i].zw,clamp(.5-p.y/1.5,0.,1.));
      float h=tip.y-p.z;
      if(h>0. && kind!=float(i)+10. && !(i==5 && kind==0. && p.z>.009)){
       float width=.015+h*.32;
       float x=tip.x+.38*h;
       float side=sign(x+binding);
       float inside=smoothstep(-width,width,side*(x-p.x))*smoothstep(-width,width,side*(p.x+binding));
       occlusion*=1.-smoothstep(0.,.12,h)*(.22*inside*exp(-h*1.5)+.12*exp(-abs(p.x-x)/width));
      }
     }
     // Reference white is the reader stock under frontal light.
     float paperLight=kind==4.?diff:min(1.,diff);
     b*=paperLight*occlusion;
    }
    gl_FragColor=vec4(b,1.);
   }
  """)
  for((i,name) in listOf("pos","normal","uv").withIndex())glBindAttribLocation(program,i,name)
  glLinkProgram(program);glGetProgramiv(program,GL_LINK_STATUS,status,0)
  check(status[0]!=0){glGetProgramInfoLog(program)}
  glUseProgram(program)
  roomCam=glGetUniformLocation(program,"room")
  camera=glGetUniformLocation(program,"cam");kind=glGetUniformLocation(program,"kind")
  binding=glGetUniformLocation(program,"binding")
  flight=glGetUniformLocation(program,"flight")
  shadowLoc=glGetUniformLocation(program,"shade[0]")
  glGenTextures(textures.size,textures,0)
  fun upload(i:Int,b:Bitmap){
   glBindTexture(GL_TEXTURE_2D,textures[i])
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR)
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
   android.opengl.GLUtils.texImage2D(GL_TEXTURE_2D,0,b,0)
  }
  upload(0,book.cover);upload(1,book.cloth);upload(2,book.block);upload(3,book.endpaper)
  for(i in 0..4){upload(i+4,book.leaves[i]);upload(i+9,book.backs[i])}
  check(glGetError()==GL_NO_ERROR)
  glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL)
  for(i in 0..2)glEnableVertexAttribArray(i)
  // All strips share this direct buffer. Its address and stride never change.
  points.position(0);glVertexAttribPointer(0,3,GL_FLOAT,false,32,points)
  points.position(3);glVertexAttribPointer(1,3,GL_FLOAT,false,32,points)
  points.position(6);glVertexAttribPointer(2,2,GL_FLOAT,false,32,points)
  points.clear()
 }
 private var center=0f
 private fun v(x:Float,y:Float,z:Float,nx:Float,ny:Float,nz:Float,u:Float,t:Float){
  points.put(x-center).put(y).put(z).put(nx).put(ny).put(nz).put(u).put(t)
 }
 private var textureIndex=-1
 private var materialIndex=-1
 private fun strip(tex:Int,material:Int){
  val count=points.position()/8
  if(textureIndex!=tex){glBindTexture(GL_TEXTURE_2D,textures[tex]);textureIndex=tex}
  if(materialIndex!=material){glUniform1f(kind,material.toFloat());materialIndex=material}
  glDrawArrays(GL_TRIANGLE_STRIP,0,count);points.clear()
 }
 // World units are page widths. The boards overhang the trimmed paper.
 private fun board(angle:Float,z:Float,front:Boolean){
  val c=cos(angle);val s=sin(angle)
  val w=1.026f;val h=.773f
  val thickness=if(front).022f else -.022f
  fun edge(x:Float,y:Float,d:Float,u:Float,t:Float,nx:Float,ny:Float,nz:Float){
   // Both faces and every edge move in the same rigid coordinate frame.
   v(x*c-d*s,y,z+x*s+d*c,nx*c-nz*s,ny,nx*s+nz*c,u,t)
  }
  for(face in 0..1){
   val outer=face==1
   val sign=if(outer==front)1f else -1f
   for(j in 0..48){
    val u=j/48f
    val joint=if(outer&&front).005f*exp(-((u-.042f)*65f).pow(2)) else 0f
    val d=if(outer)thickness-joint else 0f
    val bevel=when(j){0->-.42f;48->.42f;else-> -joint*8100f*(u-.042f)}
    for(i in 0..1)edge(w*u,h*(1-2*i),d,if(outer)u else 1-u,i.toFloat(),bevel,0f,sign)
   }
   if(!front)strip(0,2) else if(outer)strip(0,1) else strip(3,0)
  }
  for(j in 0..1)for(k in 0..1)edge(0f,h*(1-2*j),thickness*k,0f,0f,-1f,0f,0f)
  strip(0,2)
  for(i in 0..1){
   val side=1f-2*i
   for(j in 0..1)for(k in 0..1)edge(w*j,h*side,thickness*k,0f,0f,0f,side,0f)
   strip(0,2)
  }
  for(j in 0..1)for(k in 0..1)edge(w,h*(1-2*j),thickness*k,0f,0f,1f,0f,0f)
  strip(0,2)
 }
 private val bands=floatArrayOf(.05f,.166f,.832f,.948f)
 private fun spine(open:Float){
  // Both ends are sewn to their boards. Only the hollow between them flexes.
  val top=hingeHeight(open)
  fun section(u:Float,y:Float,rib:Float,ny:Float){
   val slope=(.034f-.011f*open+.009f*sin(PI.toFloat()*open)+rib)*PI.toFloat()*cos(PI.toFloat()*u)
   v(-caseBow(u,open)-rib*sin(PI.toFloat()*u),.773f-1.546f*y,
    -.164f+(top+.164f)*u,-1f,ny,-slope/(top+.164f),u,y)
  }
  for(j in 0..40)for(k in 0..1)section(j/40f,k.toFloat(),0f,0f)
  strip(1,1)
  for(mid in bands){
   for(j in 0..32)for(k in 0..1)section(j/32f,mid+(k-.5f)*.019f,.003f,.5f-k)
   strip(1,1)
  }
 }
 private fun stack(){
  for(side in 0..1){
   val sign=1f-2*side
   for(j in 0..1)for(k in 0..1)
    v(j.toFloat(),sign*.75f,-.164f*k,0f,sign,0f,j.toFloat(),k.toFloat())
   strip(2,4)
  }
  for(j in 0..1)for(k in 0..1)v(1f,.75f-1.5f*j,-.164f*k,1f,0f,0f,j.toFloat(),k.toFloat())
  strip(2,4)
 }
 private val leaves=Array(5){FloatArray(33*13*6)}
 // Integrate a damped bending mode per signature at a fixed time step.
 // Gravity changes sign as the leaf crosses vertical. The binding clamps
 // the root while the tip trails the lift and then catches up at contact.
 private val flex=Array(5){i->
  val table=FloatArray(241)
  val duration=OpeningLeaves.durations[i]*.426f*INTRO_MS/1000f
  val dt=duration/240
  val stiffness=620f+30f*i
  var q=0f
  var speed=0f
  for(k in 1..240){
   val angle=3.1415927f*k/240
   val load=-9.81f/.16f*cos(angle)*sin(angle)
   val drag=-(25f+2*i)*speed-.12f*speed*abs(speed)
   speed+=(load+drag-stiffness*q)*dt
   q+=speed*dt
   table[k]=q*(1-openingStep(k/240f,.85f,1f))
  }
  table
 }
 private val curveCos=FloatArray(33){cos(3.1415927f*(it/32f))}
 private val bindingWeight=FloatArray(33){openingStep(it/32f,0f,.21f)}
 private fun deform(i:Int,t:Float,arch:Float){
  val mesh=leaves[i]
  val frame=t*240
  val k0=min(239,frame.toInt())
  val lag=flex[i][k0]+(flex[i][k0+1]-flex[i][k0])*(frame-k0)
  PaperFlex.sample(t,angles,twist)
  val suction=if(i>0 && t<.35f)sin(PI.toFloat()*phases[i-1])*(1-openingStep(t,0f,.35f)) else 0f
  val rows=if((t==0f&&abs(suction)<.000001f)||t==1f)0 else 12
  val lift=sin(t*3.1415927f)
  val corner=OpeningLeaves.corners[i]
  val origin=.002f*(5-i)+.004f*i*t
  val descent=openingStep(t,.54f,1f)*.146f
  val curl=.112f*arch*(1-lift)
  for(row in 0..rows){
   val r=row/12f
   var x=0f;var z=origin
   for(j in 0..32){
    val u=j/32f
    val lead=if(i==0)firstLift(t,u,r) else .38f*firstLift(t,u,if(corner>0)r else 1-r)
    val theta=(3.1415927f*t+lead+(angles[j]+(r-.5f)*corner*twist[j])*bindingWeight[j]).coerceIn(0f,3.1415927f)
    // A landed leaf descends from the sewn fold onto the inside board.
    // Integrating tangent angles retains arc length through the bend.
    // Air entrained by the departing leaf lifts the exposed corner.
    val bend=.074f*suction*u*u*(1f+corner*(r-.5f))+lag*2.3f*u*u+curl*curveCos[j]*(1-2*t)+descent
    val dx=cos(theta+bend);val dz=sin(theta+bend)
    if(j>0){x+=dx/32;z+=dz/32}
    val index=(row*33+j)*6
    mesh[index]=x;mesh[index+1]=.75f-r*1.5f;mesh[index+2]=z
    mesh[index+3]=-dz;mesh[index+4]=0f;mesh[index+5]=dx
   }
  }
  if(rows==0)for(row in 1..12){
   val base=row*198
   mesh.copyInto(mesh,base,0,198)
   for(j in 0..32)mesh[base+j*6+1]=.75f-row*.125f
  }
  // Cross the transverse tangent with the lengthwise tangent. This
  // lets the light roll diagonally when one corner leads the turn.
  if(t>0f&&t<1f)for(row in 0..12)for(j in 0..32){
   val k=(row*33+j)*6
   val a=if(row==0)k else k-198
   val b=if(row==12)k else k+198
   mesh[k+4]=((mesh[b]-mesh[a])*mesh[k+3]+(mesh[b+2]-mesh[a+2])*mesh[k+5])/(mesh[a+1]-mesh[b+1])
  }
  if(t>0f&&t<1f){
   for(k in 0..1){
    val tip=(12*k*33+32)*6
    shadows[4*i+k*2]=mesh[tip]-center
    shadows[4*i+k*2+1]=mesh[tip+2]
   }
  }
 }
 private fun paper(i:Int){
  val mesh=leaves[i]
  // Two-sided strips use opposite winding, so a curled tip can show
  // the reverse print while the rest of the same leaf still faces up.
  glEnable(GL_CULL_FACE)
  // A sheet resting on a stack exposes just one face. Keep both windings
  // throughout a turn, including the first and last fraction of the bend.
  val phase=phases[i]
  for(face in 0..1){
   if((phase==0f && face==1)||(phase==1f && face==0))continue
   glCullFace(if(face==0)GL_BACK else GL_FRONT)
   val n=1f-2*face
   for(row in 0..11){
    for(j in 0..32)for(k in 0..1){
     val index=((row+k)*33+j)*6
     fun vertex(){v(mesh[index],mesh[index+1],mesh[index+2],n*mesh[index+3],n*mesh[index+4],n*mesh[index+5],
       if(face==0)j/32f else 1f-j/32f,(row+k)/12f)}
     if(j==0&&k==0&&row>0)vertex()
     vertex()
     if(j==32&&k==1&&row<11)vertex()
    }
   }
   strip(4+i+5*face,10+i)
  }
  glDisable(GL_CULL_FACE)
 }
 // Coupled angular springs. Integrate once on the render thread at
 // 120 Hz so missed display frames never stretch the woven bookmark.
 private val silk=Array(481){FloatArray(24)}.also{pose->
  val velocity=FloatArray(24)
  pose[0].fill(.19f)
  for(frame in 1..480){
   val prev=pose[frame-1]
   val time=frame/120f
   val phase=time*1000f/INTRO_MS
   val drive=.19f*(1-OpeningHinge.at(phase))+12f*(OpeningHinge.at(phase)-OpeningHinge.at(phase-.0025f))-.16f*exp(-((phase-.33f)*28f).pow(2))
   for(j in prev.indices){
    val a=prev[j]
    val before=if(j==0)drive else prev[j-1]
    val after=if(j==23)a else prev[j+1]
    val torque=3100f*(before+after-2*a)-19f*sin(a)-3.8f*velocity[j]
    velocity[j]+=torque/120
    pose[frame][j]=a+velocity[j]/120
   }
  }
 }
 private fun ribbon(t:Float){
  val frame=t*(INTRO_MS*.12f)
  val index=frame.toInt()
  var x=.27f;var z=-.087f;var y=-.736f
  for(j in 0..24){
   for(k in 0..1)v(x+k*.049f,y,z,(k-.5f)*.3f,0f,1f,k.toFloat(),j/24f)
   if(j<24){
    val a=silk[index][j]+(silk[index+1][j]-silk[index][j])*(frame-index)
    x-=sin(a)*.009f;y-=cos(a)*.009f;z-=.002f*j/24
   }
  }
  strip(0,3)
 }
 private var viewportW=1
 private var viewportH=1
 private var roomCam=0
 private fun cabinet(cab:Cabinet,zoom:Float,fly:Float,t:Float){
  // The camera passes the cut page rim. Shelf edges and the book spines
  // occupy separate depth planes. At the stop, the projection is 1:1.
  val stop=fly

  val slotLeft=.5f+(.067f-center)*zoom
  val slotTop=.5f-.670f*zoom*aspect
  val slotWidth=.866f*zoom
  val slotHeight=1.34f*zoom*aspect
  val l=slotLeft
  val top=slotTop
  val right=slotLeft+slotWidth
  val bottom=slotTop+slotHeight
  val x0=max(0,(l*viewportW).roundToInt())
  val y0=max(0,((1-bottom)*viewportH).roundToInt())
  glEnable(GL_SCISSOR_TEST)
  glScissor(x0,y0,(min(viewportW,(right*viewportW).roundToInt())-x0).coerceAtLeast(0),
   (min(viewportH,((1-top)*viewportH).roundToInt())-y0).coerceAtLeast(0))
  glClearColor(.082f,.082f,.082f,1f)
  glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
  glDepthRangef(.52f,1f)
  val first=cab.pieces.first()
  val unit=min(.42f,.52f/aspect)
  val scale=min(.80f*unit/cab.width,1.28f*unit*aspect/(first.h*2.85f))
  // Interpolate the two projected endpoints once. All vertices travel
  // in one direction, including the top lip and the recessed wood.
  val grow=scale+(1-scale)*fly
  val baseX=(.5f+.5f*unit-(cab.left+cab.width*.5f)*scale)*(1-fly)
  val baseY=(.5f-.642f*unit*aspect-cab.top*scale)*(1-fly)
  glUniform4f(roomCam,baseX,baseY,grow,1-stop)
  glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA)
  // The shelf contact ovals live outside each captured item layer.
  // Draw them over the ledge, behind all the bindings and ornaments.
  var grounded=false
  for(part in cab.pieces){
   if(!grounded && part.part!=Part.WOOD){
    grounded=true
    glDepthMask(false)
    for(item in cab.pieces){
     if(item.part!=Part.BOOK && item.part!=Part.OBJECT)continue
     val halfH=first.h*3f/213f
     for(j in 0..1)for(k in 0..1){
      v(center+item.x+item.w*(-.19f+1.48f*k),item.y+item.h+(2*j-1)*halfH,
       .006f,.925f,0f,1f,k.toFloat(),j.toFloat())
     }
     strip(14,23)
    }
    glDepthMask(true)
   }
   val c=cos(part.angle*.017453293f)
   val s=sin(part.angle*.017453293f)
   val depth=when(part.part){
    Part.WOOD->-.26f
    Part.BOOK->-.04f
    Part.OBJECT->.018f
    Part.VINE->.055f
   }
   fun point(u:Float,vv:Float,z:Float,brightness:Float){
    val dx=(u-.5f)*part.w
    val dy=(vv-1)*part.h/aspect
    val x=part.x+part.w*.5f+c*dx-s*dy
    val y=part.y+part.h+(s*dx+c*dy)*aspect
    v(center+x,y,z,brightness,0f,1f,part.u+u*part.du,part.v+vv*part.dv)
   }
   if(part.part==Part.BOOK){
    for(side in 0..1){
     for(k in 0..1)for(j in 0..1)point(side.toFloat(),k.toFloat(),depth-.092f*j,.49f)
     strip(14,21)
    }
    for(j in 0..1)for(k in 0..1)point(j.toFloat(),0f,depth-.092f*k,.77f)
    strip(14,22)
   }
   if(part.part==Part.WOOD){
    // Recess the back panel and pull both jambs and the ledge forward.
    for(row in 0..4){
     val y0=grooves[row];val y1=grooves[row+1]
     for(col in 0..5)for(k in 0..1){
      val u=jambs[col];val y=if(k==0)y0 else y1
      val front=u<=.04f||u>=.96f||y>=.925f||y<=.03f
      point(u,y,if(front).005f else depth,if(front)1.04f else .88f)
     }
     strip(14,20)
    }
   }else{
    val rounded=part.part==Part.BOOK&&part.w<part.h/aspect*.45f
    val divisions=if(rounded||part.part==Part.OBJECT)10 else 1
    for(j in 0..divisions){
     val u=j.toFloat()/divisions
     val arch=if(rounded)sin(3.1415927f*u) else if(part.part==Part.OBJECT)2.4f*sin(3.1415927f*u) else 0f
     for(k in 0..1)point(u,k.toFloat(),depth+arch*.009f,1f+.06f*arch)
    }
    strip(14,20)
   }
  }
  glDisable(GL_BLEND);glDisable(GL_SCISSOR_TEST)
  glDepthRangef(0f,.48f)
  glUniform4f(roomCam,0f,0f,0f,0f)
 }
 private val grooves=floatArrayOf(0f,.03f,.082f,.87f,.925f,1f)
 private val jambs=floatArrayOf(0f,.04f,.082f,.918f,.96f,1f)

 private var assembled=false
 private var binding=0
 private var flight=0
 fun frame(clock:Float,book:OpeningBook){
  val t=if(clock<0f)WAIT_TIME else clock
  if(!assembled)book.cabinet?.let{cab->
   val image=cab.atlas
   glBindTexture(GL_TEXTURE_2D,textures[14]);textureIndex=14
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR)
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
   android.opengl.GLUtils.texImage2D(GL_TEXTURE_2D,0,image,0)
   check(glGetError()==GL_NO_ERROR)
   assembled=true
  }
  val fly=shelfFlight(t)
  val full=plateWidth(aspect)
  glUniform3f(flight,fly,full,full*1.5f*aspect)
  glDepthRangef(0f,1f)
  val open=OpeningHinge.at(t)
  val pull=cameraEase((t-.11f)/.226f)
  val settle=cameraEase((t-.355f)/.18f)
  val flip=((sheetTime(t)-.283f)/.426f).coerceIn(0f,1f)
  center=.46f*(1-pull)
  val span=min(.42f,.52f/aspect)
  val initial=min(.66f,.47f/aspect)*(.92f+.08f*openingStep(t,0f,.17f))*(1-pull)+span*pull
  val zoom=initial+(full-initial)*fly
  center+=plateCenter(fly,zoom,full)
  glUniform1f(binding,center)
  glClearColor(.066f,.069f,.065f,1f);glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
  glUniform4f(camera,1f,zoom*2*aspect,0f,0f)
  for(j in 0..1)for(k in 0..1)v(center+2*j-1,(2f*k-1)/(zoom*2*aspect),0f,0f,0f,1f,j.toFloat(),k.toFloat())
  strip(0,8)
  glClear(GL_DEPTH_BUFFER_BIT)
  glUniform4f(camera,zoom*2,zoom*2*aspect,(.51f-.31f*pull)*(1-settle),(.415f-.20f*pull)*(1-settle))
  val cycle=if(clock<0f)-clock else 0f
  val rest=openingStack(phases,flip,cycle)
  val resting=rest%10-1
  val landed=rest/10-1
  shadows.fill(-1f)
  val arch=openingStep(open,.38f,1f)
  for(i in 0..4)if(i==resting||i==landed||phases[i]>0f&&phases[i]<1f)
   deform(i,phases[i],arch)
  if(open<.63f){
   val angle=boardAngle(open)
   shadows[20]=1.026f*cos(angle)-center
   shadows[21]=(1.026f*sin(angle)+hingeHeight(open))*(1-openingStep(open,.30f,.63f))
   shadows[22]=shadows[20];shadows[23]=shadows[21]
  }
  glUniform4fv(shadowLoc,6,shadows,0)
  board(0f,-.164f,false)
  stack()
  spine(open)
  ribbon(sheetTime(t))
  // Sewn channel connecting the text block to the moving case.
  for(j in 0..1)for(k in 0..1)v(-.004f*j,.75f-1.5f*k,-.164f*j, -1f,0f,0f,k.toFloat(),j.toFloat())
  strip(0,2)
  // The cut endpaper and cavity share the hinge projection.
  for(j in 0..32){
   val u=j/32f
   val depth=.033f*arch*(1-fly)*sin(3.1415927f*u)
   val normal=-.104f*arch*(1-fly)*cos(3.1415927f*u)
   for(k in 0..1)v(u,.75f-1.5f*k,depth,normal,0f,1f,u,k.toFloat())
  }
  strip(3,0)
  if(assembled&&t>.535f)book.cabinet?.let{cabinet(it,zoom,fly,t)}
  for(i in 0..4)if(i==resting||i==landed||phases[i]>0f&&phases[i]<1f)paper(i)
  board(boardAngle(open),hingeHeight(open),true)
  check(eglSwapBuffers(display,surface))
 }
}
