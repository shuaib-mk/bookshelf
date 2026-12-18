package app.q04ti.shelf.compose

import android.graphics.*

/** Invert the cylindrical fold in page coordinates, once per visible pixel. */
@androidx.annotation.RequiresApi(33)
internal class PageShader {
 private val program=RuntimeShader("""
 uniform shader page;
 uniform shader grain;
 uniform float2 bounds;
 uniform float2 origin;
 uniform float2 normal;
 uniform float radius;
 uniform float amount;
 layout(color) uniform half4 paper;
 bool inside(float2 p){
   return p.x >= 0. && p.y >= 0. && p.x < bounds.x && p.y < bounds.y;
 }
 half4 main(float2 p){
   float s=dot(p-origin,normal);
   float arc=1.57079633*radius;
   float k=(s+arc)/radius;
   float shadow=.267*clamp(1.-(k-1.)*.5,0.,1.);
   if(k>1.) return half4(0.,0.,0.,shadow);
   float u=k<0.?s:radius*asin(clamp(k,0.,1.))-arc;
   float2 back=p-normal*(u+s);
   if(inside(back)){
     half4 color=mix(page.eval(back),paper,.894);
     half4 pattern=grain.eval(back)*amount;
     color=color*(1.-pattern.a)+pattern;
     return half4(color.rgb*(k>=0.?.95:.96),1.);
   }
   float2 front=p+normal*(u-s);
   if(inside(front)){
     half bend=half(max(0.,k));
     return half4(page.eval(front).rgb*(1.-.24*bend*bend*bend),1.);
   }
   return half4(0.,0.,0.,shadow);
 }
 """)
 private val paint=Paint().apply{shader=program}
 private var bound:Bitmap?=null
 fun render(c:Canvas,b:Bitmap,x:Float,y:Float,nx:Float,ny:Float,r:Float,paper:Int,grain:Paint){
 if(bound!==b){
 program.setInputShader("page",BitmapShader(b,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP).apply{setFilterMode(BitmapShader.FILTER_MODE_LINEAR)})
 program.setInputShader("grain",grain.shader?:BitmapShader(b,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP))
 program.setFloatUniform("amount",if(grain.shader==null)0f else grain.alpha/255f)
 program.setColorUniform("paper",paper)
 program.setFloatUniform("bounds",b.width.toFloat(),b.height.toFloat())
 bound=b
 }
 program.setFloatUniform("origin",x,y)
 program.setFloatUniform("normal",nx,ny)
 program.setFloatUniform("radius",maxOf(.01f,r))
 c.drawRect(0f,0f,b.width.toFloat(),b.height.toFloat(),paint)
 }
}
