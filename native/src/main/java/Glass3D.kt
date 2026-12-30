package app.q04ti.shelf.compose

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.*
import android.opengl.EGL14.*
import android.opengl.GLES20.*
import android.os.Handler
import android.os.HandlerThread
import android.view.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.compose.LocalActivity
import androidx.lifecycle.*
import java.nio.*
import kotlin.math.*

internal class SandMotion {
 var bottom=1f
 var flow=0f
 private var session=false
 private var reversed=false
 fun step(dt:Float,down:Float,active:Boolean,running:Boolean,fraction:Float){
  if(session!=active){bottom=if(active)fraction else 1f;session=active;reversed=false}
  flow=0f
  if(active&&!running){if(fraction>=1f)bottom=1f;return}
  val speed=((abs(down)-.46f)/.54f).coerceIn(0f,1f)
  if(speed==0f)return
  if(down>0){
   reversed=true
   bottom=max(0f,bottom-dt*speed/7f)
   if(bottom>0f)flow=1f
  }else{
   val goal=if(active)fraction else 1f
   if(bottom<goal)bottom=min(goal,bottom+dt*speed/7f)
   if(!reversed&&active)bottom=goal
   if(bottom>=goal)reversed=false
   if(bottom<goal||running&&bottom<1f)flow=-1f
  }
 }
}

// Keep a single immutable copy of the packed mesh for subsequent tab visits.
private object GlassModel {
 @Volatile private var mesh:ByteArray?=null
 fun bytes(context:Context)=mesh?:synchronized(this){
  mesh?:context.assets.open("glass.bin").use{it.readBytes()}.also{mesh=it}
 }
}
private class GlassGpu(val context:Context,texture:SurfaceTexture){
 val display=eglGetDisplay(EGL_DEFAULT_DISPLAY)
 val config=arrayOfNulls<android.opengl.EGLConfig>(1)
 val ctx:android.opengl.EGLContext
 val surface:android.opengl.EGLSurface
 val program:Int
 val opaque:Int
 val total:Int
 val levels=FloatArray(181*101)
 val model:Int
 val gravity:Int
 val state:Int
 val fit:Int
 init{
  check(eglInitialize(display,null,0,null,0))
  val attr=intArrayOf(EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,EGL_SURFACE_TYPE,EGL_WINDOW_BIT,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_DEPTH_SIZE,16,EGL_NONE)
  check(eglChooseConfig(display,attr,0,config,0,1,IntArray(1),0)&&config[0]!=null)
  ctx=eglCreateContext(display,config[0],EGL_NO_CONTEXT,intArrayOf(EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE),0)
  surface=eglCreateWindowSurface(display,config[0],texture,intArrayOf(EGL_NONE),0)
  check(eglMakeCurrent(display,surface,surface,ctx))
  program=glCreateProgram()
  fun attach(type:Int,name:String){
   val sh=glCreateShader(type)
   glShaderSource(sh,context.assets.open(name).bufferedReader().use{it.readText()})
   glCompileShader(sh)
   val status=IntArray(1);glGetShaderiv(sh,GL_COMPILE_STATUS,status,0)
   check(status[0]!=0){glGetShaderInfoLog(sh)}
   glAttachShader(program,sh);glDeleteShader(sh)
  }
  attach(GL_VERTEX_SHADER,"glass.vert");attach(GL_FRAGMENT_SHADER,"glass.frag")
  glLinkProgram(program)
  val status=IntArray(1);glGetProgramiv(program,GL_LINK_STATUS,status,0)
  check(status[0]!=0){glGetProgramInfoLog(program)}
  glUseProgram(program)
  model=glGetUniformLocation(program,"model");gravity=glGetUniformLocation(program,"gravity")
  state=glGetUniformLocation(program,"state");fit=glGetUniformLocation(program,"fit")
  val raw=GlassModel.bytes(context)
  val bytes=ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
  opaque=bytes.int;total=bytes.int
  bytes.asFloatBuffer().get(levels)
  val size=raw.size-8-levels.size*4-total*2
  val mesh=ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
  mesh.put(raw,raw.size-size-total*2,size);mesh.rewind()
  glGenBuffers(1,status,0);glBindBuffer(GL_ARRAY_BUFFER,status[0])
  glBufferData(GL_ARRAY_BUFFER,size,mesh,GL_STATIC_DRAW)
  val indices=ByteBuffer.allocateDirect(total*2).order(ByteOrder.nativeOrder())
  indices.put(raw,raw.size-total*2,total*2);indices.rewind()
  glGenBuffers(1,status,0);glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,status[0])
  glBufferData(GL_ELEMENT_ARRAY_BUFFER,total*2,indices,GL_STATIC_DRAW)
  for((i,name) in listOf("pos","normal","kind").withIndex()){
   val a=glGetAttribLocation(program,name)
   glEnableVertexAttribArray(a);glVertexAttribPointer(a,if(i==2)1 else 3,GL_FLOAT,false,28,i*12)
  }
  glEnable(GL_DEPTH_TEST);glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA)
 }
 fun level(d:Float,f:Float):Float{
  if(f<=0f)return 2f
  val a=acos(d.coerceIn(-1f,1f))*57.29578f
  val i=a.toInt().coerceIn(0,179)
  val amount=f*86
  val j=amount.toInt()
  fun row(k:Int):Float{
   val u=k*101+j
   return levels[u]+(levels[u+1]-levels[u])*(amount-j)
  }
  return row(i)+(row(i+1)-row(i))*(a-i)
 }
 fun draw(w:Int,h:Int,m:FloatArray,g:FloatArray,s:SandMotion,phase:Float){
  glViewport(0,0,w,h)
  glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
  glUniformMatrix3fv(model,1,false,m,0)
  glUniform3fv(gravity,1,g,0)
  glUniform4f(state,level(g[1],1-s.bottom),level(-g[1],s.bottom),phase,s.flow)
  val scale=min(h*.84f,w/(.72f+.46f*abs(m[3])))
  glUniform2f(fit,scale/w,scale/h)
  glDrawElements(GL_TRIANGLES,opaque,GL_UNSIGNED_SHORT,0)
  glEnable(GL_BLEND);glDepthMask(false)
  glDrawElements(GL_TRIANGLES,total-opaque,GL_UNSIGNED_SHORT,opaque*2)
  glDepthMask(true);glDisable(GL_BLEND)
  eglSwapBuffers(display,surface)
 }
 fun close(){
  eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT)
  eglDestroySurface(display,surface);eglDestroyContext(display,ctx);eglTerminate(display);eglReleaseThread()
 }
}

private class GlassView(context:Context,val fail:()->Unit):TextureView(context),TextureView.SurfaceTextureListener,SensorEventListener{
 private val worker=HandlerThread("Shelf hourglass").apply{start()}
 private val thread=Handler(worker.looper)
 private val sensors=context.getSystemService(SensorManager::class.java)
 private val sensor by lazy(LazyThreadSafetyMode.NONE){sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)?:sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)}
 private val sand=SandMotion()
 private var gpu:GlassGpu?=null
 private var start=0L;private var saved=0L;private var limit=0L
 private var pitch=-.18f;private var yaw=.21f;private var roll=0f
 private val m=FloatArray(9)
 private val g=floatArrayOf(0f,-1f,0f)
 private var x=0f;private var y=-1f;private var z=0f
 private var w=0;private var h=0
 private var last=0L
 private var enabledNow=false
 private var pending=false
 private var running=false
 private var vx=0f;private var vy=0f
 private var touching=false
 private var flip=0f
 var tap:()->Unit={}
 @Volatile private var orientation=0
 init{isOpaque=false;surfaceTextureListener=this;contentDescription="Hourglass. Drag to rotate. Double tap to flip."}
 private fun wake(){
  if(pending||!enabledNow||gpu==null)return
  pending=true;thread.post(frame)
 }
 private val frame=object:Runnable{
  override fun run(){
   pending=false
   val renderer=gpu?:return
   if(!enabledNow||w<=0||h<=0)return
   val now=android.os.SystemClock.uptimeMillis()
   val dt=((now-last)*.001f).coerceIn(.001f,.05f);last=now
   if(abs(flip)>.001f){
    val angle=flip*(1-exp(-9f*dt))
    pitch+=angle;flip-=angle
   }
   if(!touching){
    pitch+=vy*dt;yaw+=vx*dt
    val damping=exp(-6f*dt);vy*=damping;vx*=damping
   }
   val ca=cos(yaw);val sa=sin(yaw);val cb=cos(pitch);val sb=sin(pitch);val cr=cos(roll);val sr=sin(roll)
   m[0]=cr*ca-sr*sb*sa;m[1]=sr*ca+cr*sb*sa;m[2]=-cb*sa
   m[3]=-sr*cb;m[4]=cr*cb;m[5]=sb
   m[6]=cr*sa+sr*sb*ca;m[7]=sr*sa-cr*sb*ca;m[8]=cb*ca
   // At exact inversion a normalized lerp can stall. Nudge along a perpendicular.
   val alignment=x*(g[0]*m[0]+g[1]*m[3]+g[2]*m[6])+y*(g[0]*m[1]+g[1]*m[4]+g[2]*m[7])+z*(g[0]*m[2]+g[1]*m[5]+g[2]*m[8])
   if(alignment<-.99f)g[if(abs(g[0])<.8f)0 else 1]+=.18f
   var error=0f
   for(i in 0..2){
    val a=i*3
    val delta=x*m[a]+y*m[a+1]+z*m[a+2]-g[i]
    error+=abs(delta);g[i]+=delta*(1-exp(-12*dt))
   }
   val len=sqrt(g[0]*g[0]+g[1]*g[1]+g[2]*g[2])
   if(len>.1f)for(i in 0..2)g[i]/=len
   val ms=saved+if(start>0)(System.currentTimeMillis()-start).coerceAtLeast(0) else 0
   val f=if(limit>0)(ms.toFloat()/limit).coerceIn(0f,1f) else (ms%3600000)/3600000f
   sand.step(dt,g[1],(ms>0||start>0)&&f<1f,start>0&&f<1f,f)
   renderer.draw(w,h,m,g,sand,(now%410)/410f)
   val moving=abs(flip)>.001f||error>.008f||abs(vx)+abs(vy)>.015f
   if(moving||sand.flow!=0f){
    // Schedule from frame start so GPU submission time does not add to the interval.
    pending=true
    thread.postAtTime(this,now+if(moving||touching)16L else 33L)
   }
  }
 }
 fun session(t:Long,ms:Long,l:Long){thread.post{
  if(start!=t||saved!=ms||limit!=l){start=t;saved=ms;limit=l;wake()}
 }}
 fun active(value:Boolean){
  orientation=display?.rotation?:0
  if(value==running)return
  running=value
  // Serialize sensor binder calls with the renderer, including final teardown.
  thread.post{
   enabledNow=value
   if(value){
    wake()
    sensor?.let{sensors.registerListener(this,it,33000,thread)}
   }else sensors.unregisterListener(this)
  }
 }
 override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
 override fun onSensorChanged(event:SensorEvent){
  val a=event.values
  val norm=sqrt(a[0]*a[0]+a[1]*a[1]+a[2]*a[2])
  if(norm<2)return
  val u=-a[0]/norm;val v=-a[1]/norm
  val nx=when(orientation){1->v;2->-u;3->-v;else->u}
  val ny=when(orientation){1->-u;2->-v;3->u;else->v}
  val nz=-a[2]/norm
  if(abs(nx-x)+abs(ny-y)+abs(nz-z)>.017f){x=nx;y=ny;z=nz;wake()}
 }
 private val gestures=GestureDetector(context,object:GestureDetector.SimpleOnGestureListener(){
  override fun onDown(e:MotionEvent):Boolean{thread.post{touching=true;vx=0f;vy=0f};return true}
  override fun onSingleTapConfirmed(e:MotionEvent):Boolean{tap();return true}
  override fun onDoubleTap(e:MotionEvent):Boolean{thread.post{flip=PI.toFloat();wake()};return true}
  override fun onScroll(a:MotionEvent?,b:MotionEvent,dx:Float,dy:Float):Boolean{
   val scale=5f/height
   thread.post{yaw-=dx*scale;pitch-=dy*scale;wake()};return true
  }
  override fun onFling(a:MotionEvent?,b:MotionEvent,vX:Float,vY:Float):Boolean{
   val scale=3f/height
   thread.post{vx=(vX*scale).coerceIn(-7f,7f);vy=(vY*scale).coerceIn(-7f,7f);wake()};return true
  }
 })
 private var angle=0f
 override fun onTouchEvent(e:MotionEvent):Boolean{
  if(e.actionMasked==MotionEvent.ACTION_DOWN)parent?.requestDisallowInterceptTouchEvent(true)
  if(e.pointerCount>1){
   val a=atan2(e.getY(1)-e.getY(0),e.getX(1)-e.getX(0))
   val diff=a-angle;angle=a
   if(e.actionMasked==MotionEvent.ACTION_MOVE)thread.post{roll-=diff;wake()}
  }else gestures.onTouchEvent(e)
  if(e.actionMasked==MotionEvent.ACTION_UP||e.actionMasked==MotionEvent.ACTION_CANCEL){
   parent?.requestDisallowInterceptTouchEvent(false);thread.post{touching=false;wake()}
  }
  return true
 }
 override fun onSurfaceTextureAvailable(t:SurfaceTexture,width:Int,height:Int){
  orientation=display?.rotation?:0
  thread.post{
   w=width;h=height
   try{gpu=GlassGpu(context,t);wake()}catch(e:Exception){android.util.Log.e("ShelfGlass","Renderer unavailable",e);post{fail()}}
  }
 }
 override fun onSurfaceTextureSizeChanged(t:SurfaceTexture,width:Int,height:Int){thread.post{w=width;h=height;wake()}}
 override fun onSurfaceTextureUpdated(t:SurfaceTexture){}
 override fun onSurfaceTextureDestroyed(t:SurfaceTexture):Boolean{
  if(!thread.post{gpu?.close();gpu=null;t.release()})return true
  return false
 }
 fun dispose(){active(false);thread.post{gpu?.close();gpu=null};worker.quitSafely()}
}

@Composable internal fun ReadingGlass(lib:Library,start:Long,limit:Long,mod:Modifier,enabled:Boolean=true,tap:()->Unit={}){
 val life=(LocalActivity.current as androidx.activity.ComponentActivity).lifecycle
 var fallback by remember{mutableStateOf(false)}
 if(fallback){if(enabled)FlatGlass(lib,start,limit,mod);return}
 val saved=lib.data.optLong("elapsed")
 val context=androidx.compose.ui.platform.LocalContext.current
 val view=remember{GlassView(context){fallback=true}}
 DisposableEffect(view){onDispose{view.dispose()}}
 DisposableEffect(view,life,enabled){
  val observer=LifecycleEventObserver{_,event->
   if(event==Lifecycle.Event.ON_RESUME)view.active(enabled)
   if(event==Lifecycle.Event.ON_PAUSE)view.active(false)
  }
  life.addObserver(observer)
  onDispose{life.removeObserver(observer);view.active(false)}
 }
 AndroidView(factory={view},modifier=mod,update={it.tap=tap;it.session(start,saved,limit)})
}
