/* BYG real on-device OpenGL ES model preview. MIT. No WebView, network, uploaded files or model scripts. */
package com.shakil.byg.editor;
import android.app.*;
import android.graphics.*;
import android.opengl.*;
import android.opengl.Matrix;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.FloatBuffer;
import java.util.concurrent.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public final class ModelPreviewActivity extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();private Preview view;private TextView status;private File root;private boolean cleanup;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);requestWindowFeature(Window.FEATURE_NO_TITLE);getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(1);layout.setBackgroundColor(Color.rgb(8,8,8));layout.setPadding(14,12,14,12);setContentView(layout);layout.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(14+i.getSystemWindowInsetLeft(),12+i.getSystemWindowInsetTop(),14+i.getSystemWindowInsetRight(),12+i.getSystemWindowInsetBottom());return i;});layout.requestApplyInsets();
        TextView title=new TextView(this);title.setText("BYG  /  3D PREVIEW");title.setTextSize(19);title.setTextColor(Color.WHITE);layout.addView(title);status=new TextView(this);status.setTag("model_preview_status");status.setText("Loading the real downloaded glTF/GLB geometry…");status.setTextColor(Color.LTGRAY);status.setTextSize(11);layout.addView(status);
        view=new Preview();view.setContentDescription("Interactive 3D model preview. Drag to orbit; pinch to zoom.");layout.addView(view,new LinearLayout.LayoutParams(-1,0,1));LinearLayout controls=new LinearLayout(this);for(String label:new String[]{"Reset view","Back"}){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundColor(Color.rgb(24,24,24));b.setOnClickListener(v->{if(label.equals("Back"))finish();else view.reset();});controls.addView(b,new LinearLayout.LayoutParams(0,54,1));}layout.addView(controls);
        try{
            String rawRoot=getIntent().getStringExtra("byg_preview_root"),rawScene=getIntent().getStringExtra("byg_preview_scene");if(rawRoot==null||rawScene==null)throw new IOException("No validated model was selected.");root=new File(rawRoot).getCanonicalFile();File scene=new File(rawScene).getAbsoluteFile();cleanup=getIntent().getBooleanExtra("byg_preview_cleanup",false)&&root.getPath().startsWith(new File(getCacheDir(),"byg-assets").getCanonicalPath()+File.separator);
            worker.execute(()->{try{GltfPreview.Model model=GltfPreview.load(scene,root);runOnUiThread(()->{if(isFinishing()||isDestroyed())return;view.model(model);status.setText(model.triangles+" real triangles · "+model.images.size()+" base-colour texture(s)\n"+model.note);});}catch(IOException|RuntimeException e){failure(e.getMessage());}catch(OutOfMemoryError e){failure("Model exceeds the phone preview memory budget. Try a lower-detail asset or open it in the native editor.");}});
        }catch(IOException e){failure(e.getMessage());}
    }
    private void failure(String message){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())status.setText("3D preview unavailable: "+message+"\nNo placeholder shape or unrelated model was substituted.");});}
    @Override protected void onResume(){super.onResume();if(view!=null)view.onResume();}
    @Override protected void onPause(){if(view!=null)view.onPause();super.onPause();}
    @Override protected void onDestroy(){worker.shutdownNow();if(cleanup&&root!=null)AssetImporter.remove(root);super.onDestroy();}
    private final class Preview extends GLSurfaceView {
        private final ModelRenderer renderer=new ModelRenderer();private final ScaleGestureDetector scale;private float previousX,previousY;
        Preview(){super(ModelPreviewActivity.this);setEGLContextClientVersion(2);setPreserveEGLContextOnPause(true);setRenderer(renderer);setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);scale=new ScaleGestureDetector(ModelPreviewActivity.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector detector){renderer.distance=Math.max(1.8f,Math.min(12,renderer.distance/detector.getScaleFactor()));requestRender();return true;}});}
        void model(GltfPreview.Model m){queueEvent(()->{renderer.data=m;renderer.uploaded=false;});requestRender();}
        void reset(){renderer.yaw=25;renderer.pitch=18;renderer.distance=3.8f;requestRender();}
        @Override public boolean onTouchEvent(MotionEvent e){scale.onTouchEvent(e);if(e.getActionMasked()==MotionEvent.ACTION_DOWN){previousX=e.getX();previousY=e.getY();return true;}if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&e.getPointerCount()==1&&!scale.isInProgress()){renderer.yaw+=(e.getX()-previousX)*0.4f;renderer.pitch=Math.max(-85,Math.min(85,renderer.pitch+(e.getY()-previousY)*0.35f));requestRender();}previousX=e.getX();previousY=e.getY();return true;}
    }
    private final class ModelRenderer implements GLSurfaceView.Renderer {
        volatile float yaw=25,pitch=18,distance=3.8f;GltfPreview.Model data;boolean uploaded;private int program,position,normal,uv,mvp,color,hasTexture,sampler;private int[] textures=new int[0];private float aspect=1;private final float[] projection=new float[16],camera=new float[16],matrix=new float[16];
        private int shader(int type,String code){int shader=GLES20.glCreateShader(type);GLES20.glShaderSource(shader,code);GLES20.glCompileShader(shader);int[] ok=new int[1];GLES20.glGetShaderiv(shader,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException("Phone GPU could not compile the preview shader.");return shader;}
        public void onSurfaceCreated(GL10 unused,EGLConfig config){try{
            GLES20.glClearColor(0.025f,0.025f,0.025f,1);GLES20.glEnable(GLES20.GL_DEPTH_TEST);GLES20.glDisable(GLES20.GL_CULL_FACE);GLES20.glEnable(GLES20.GL_BLEND);GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
            int vertex=shader(GLES20.GL_VERTEX_SHADER,"uniform mat4 uMVP; attribute vec3 aPosition; attribute vec3 aNormal; attribute vec2 aUV; varying vec3 vNormal; varying vec2 vUV; void main(){gl_Position=uMVP*vec4(aPosition,1.0);vNormal=aNormal;vUV=aUV;}");
            int fragment=shader(GLES20.GL_FRAGMENT_SHADER,"precision mediump float; uniform vec4 uColor; uniform sampler2D uTexture; uniform bool uHasTexture; varying vec3 vNormal; varying vec2 vUV; void main(){vec4 c=uColor;if(uHasTexture)c*=texture2D(uTexture,vUV);if(c.a<0.04)discard;float light=0.30+0.70*abs(dot(normalize(vNormal),normalize(vec3(0.45,0.8,0.5))));gl_FragColor=vec4(c.rgb*light,c.a);}");
            program=GLES20.glCreateProgram();GLES20.glAttachShader(program,vertex);GLES20.glAttachShader(program,fragment);GLES20.glLinkProgram(program);GLES20.glDeleteShader(vertex);GLES20.glDeleteShader(fragment);int[] ok=new int[1];GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException("Phone GPU could not link the 3D preview.");position=GLES20.glGetAttribLocation(program,"aPosition");normal=GLES20.glGetAttribLocation(program,"aNormal");uv=GLES20.glGetAttribLocation(program,"aUV");mvp=GLES20.glGetUniformLocation(program,"uMVP");color=GLES20.glGetUniformLocation(program,"uColor");hasTexture=GLES20.glGetUniformLocation(program,"uHasTexture");sampler=GLES20.glGetUniformLocation(program,"uTexture");textures=new int[0];uploaded=false;
        }catch(RuntimeException e){program=0;failure(e.getMessage());}}
        public void onSurfaceChanged(GL10 unused,int width,int height){GLES20.glViewport(0,0,width,height);aspect=(float)width/Math.max(1,height);}
        private void textures(){if(textures.length>0)GLES20.glDeleteTextures(textures.length,textures,0);textures=new int[data.images.size()];int pixels=0;boolean failed=false;
            for(int i=0;i<textures.length;i++){
                byte[] bytes=data.images.get(i);BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);if(options.outWidth<=0||options.outHeight<=0||options.outWidth>8192||options.outHeight>8192||(long)options.outWidth*options.outHeight>33554432){failed=true;continue;}int sample=1;while(options.outWidth/sample>2048||options.outHeight/sample>2048)sample*=2;int estimated=(options.outWidth/sample)*(options.outHeight/sample);if(pixels+estimated>8*1024*1024){failed=true;continue;}options.inJustDecodeBounds=false;options.inSampleSize=sample;options.inPreferredConfig=Bitmap.Config.ARGB_8888;Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);if(bitmap==null){failed=true;continue;}pixels+=bitmap.getWidth()*bitmap.getHeight();int[] id=new int[1];GLES20.glGenTextures(1,id,0);textures[i]=id[0];GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,id[0]);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bitmap,0);bitmap.recycle();}
            uploaded=true;if(failed)runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())status.append("\nSome textures were omitted because decoding/dimension/8-megapixel GPU texture limits were exceeded.");});
        }
        public void onDrawFrame(GL10 unused){GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);if(data==null||program==0)return;
            try{if(!uploaded)textures();Matrix.perspectiveM(projection,0,42,aspect,0.05f,40);double a=Math.toRadians(yaw),b=Math.toRadians(pitch);Matrix.setLookAtM(camera,0,(float)(Math.sin(a)*Math.cos(b)*distance),(float)(Math.sin(b)*distance),(float)(Math.cos(a)*Math.cos(b)*distance),0,0,0,0,1,0);Matrix.multiplyMM(matrix,0,projection,0,camera,0);GLES20.glUseProgram(program);GLES20.glUniformMatrix4fv(mvp,1,false,matrix,0);GLES20.glUniform1i(sampler,0);GLES20.glEnableVertexAttribArray(position);GLES20.glEnableVertexAttribArray(normal);GLES20.glEnableVertexAttribArray(uv);
                for(GltfPreview.Primitive p:data.primitives){FloatBuffer vertices=p.vertices;vertices.position(0);GLES20.glVertexAttribPointer(position,3,GLES20.GL_FLOAT,false,32,vertices);vertices.position(3);GLES20.glVertexAttribPointer(normal,3,GLES20.GL_FLOAT,false,32,vertices);vertices.position(6);GLES20.glVertexAttribPointer(uv,2,GLES20.GL_FLOAT,false,32,vertices);GLES20.glUniform4fv(color,1,p.color,0);int texture=p.texture>=0&&p.texture<textures.length?textures[p.texture]:0;GLES20.glUniform1i(hasTexture,texture==0?0:1);GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,p.count);}GLES20.glDisableVertexAttribArray(position);GLES20.glDisableVertexAttribArray(normal);GLES20.glDisableVertexAttribArray(uv);
            }catch(RuntimeException e){program=0;failure("GPU model preview failed: "+e.getMessage());}catch(OutOfMemoryError e){program=0;failure("Phone GPU/texture memory budget exceeded.");}
        }
    }
}
