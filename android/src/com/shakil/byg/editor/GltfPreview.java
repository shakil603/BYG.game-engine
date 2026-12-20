/* BYG bounded read-only glTF 2 geometry loader. MIT. No network, scripts, plug-ins or animation execution. */
package com.shakil.byg.editor;
import java.io.*;
import java.net.*;
import java.nio.*;
import java.util.*;
import org.json.*;

public final class GltfPreview {
    public static final int MAX_VERTICES=600000,MAX_TEXTURES=16;
    public static final class Primitive {
        public final FloatBuffer vertices;public final int count,texture;public final float[] color;
        Primitive(float[] values,int texture,float[] color){vertices=ByteBuffer.allocateDirect(values.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();vertices.put(values).position(0);count=values.length/8;this.texture=texture;this.color=color;}
    }
    public static final class Model {
        public final List<Primitive> primitives;public final List<byte[]> images;public final int triangles;public final String note;
        Model(List<Primitive> p,List<byte[]> images,int triangles,String note){primitives=Collections.unmodifiableList(p);this.images=Collections.unmodifiableList(images);this.triangles=triangles;this.note=note;}
    }
    private JSONObject json;private final List<byte[]> buffers=new ArrayList<>(),images=new ArrayList<>();private final Map<Integer,Integer> loadedImages=new HashMap<>();private final List<Primitive> primitives=new ArrayList<>();
    private File folder;private int vertices,visits,imageBytes;private final float[] minimum={Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY,Float.POSITIVE_INFINITY},maximum={Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY,Float.NEGATIVE_INFINITY};
    private GltfPreview(){}
    public static Model load(File scene,File allowedRoot)throws IOException {
        GltfPreview loader=new GltfPreview();loader.folder=scene.getCanonicalFile().getParentFile();File root=allowedRoot.getCanonicalFile();
        if(!scene.getAbsoluteFile().equals(scene.getCanonicalFile())||!scene.getCanonicalPath().startsWith(root.getPath()+File.separator)||!root.isDirectory())throw new IOException("Preview scene leaves its approved asset folder.");
        return loader.read(scene,root);
    }
    private Model read(File scene,File root)throws IOException {
        try {
            byte[] binary=null,source;
            if(scene.getName().toLowerCase(Locale.ROOT).endsWith(".glb")) {
                try(RandomAccessFile file=new RandomAccessFile(scene,"r")){if(file.length()<20||file.length()>64*1024*1024)throw new IOException("Preview GLB exceeds 64 MiB or is incomplete.");byte[] h=new byte[20];file.readFully(h);if(le(h,0)!=0x46546c67||le(h,4)!=2||(le(h,8)&0xffffffffL)!=file.length()||le(h,16)!=0x4e4f534a)throw new IOException("Invalid preview GLB header.");int n=le(h,12);if(n<=0||n>AssetImporter.MAX_JSON||20L+n>file.length()||(n&3)!=0)throw new IOException("Invalid preview GLB JSON chunk.");source=new byte[n];file.readFully(source);while(file.getFilePointer()<file.length()){byte[] ch=new byte[8];if(file.length()-file.getFilePointer()<8)throw new IOException("Truncated GLB chunk.");file.readFully(ch);int len=le(ch,0),type=le(ch,4);if(len<0||(len&3)!=0||len>64*1024*1024||file.getFilePointer()+len>file.length())throw new IOException("Invalid GLB chunk length.");if(type==0x004e4942){if(binary!=null)throw new IOException("Multiple GLB binary chunks are unsupported.");binary=new byte[len];file.readFully(binary);}else file.seek(file.getFilePointer()+len);}}
            }else source=AiWorkspace.read(scene,AssetImporter.MAX_JSON);
            String text=AiContext.text(source).trim();AiProtocol.checkNesting(text);json=new JSONObject(text);if(!json.getJSONObject("asset").getString("version").equals("2.0"))throw new IOException("Only glTF 2.0 preview is supported.");
            JSONArray required=json.optJSONArray("extensionsRequired");if(required!=null)for(int i=0;i<required.length();i++){String ext=required.getString(i);if(ext.equals("KHR_draco_mesh_compression")||ext.equals("EXT_meshopt_compression"))throw new IOException("Compressed Draco/meshopt geometry needs the native editor; this mobile preview does not decode it.");}
            JSONArray b=json.optJSONArray("buffers");int total=0;if(b!=null){if(b.length()>128)throw new IOException("Too many model buffers.");for(int i=0;i<b.length();i++){JSONObject entry=b.getJSONObject(i);byte[] data=entry.has("uri")?resource(entry.getString("uri"),root,64*1024*1024):binary;if(data==null||entry.getLong("byteLength")<0||entry.getLong("byteLength")>data.length)throw new IOException("Missing/truncated glTF buffer.");total+=data.length;if(total>64*1024*1024)throw new IOException("Preview buffers exceed 64 MiB.");buffers.add(data);}}
            JSONArray nodes=json.optJSONArray("nodes"),scenes=json.optJSONArray("scenes");
            if(nodes!=null&&nodes.length()>512)throw new IOException("Preview exceeds 512 nodes.");
            if(nodes!=null&&nodes.length()>0) {
                List<Integer> roots=new ArrayList<>();
                if(scenes!=null&&scenes.length()>0){JSONArray chosen=scenes.getJSONObject(json.optInt("scene",0)).getJSONArray("nodes");for(int i=0;i<chosen.length();i++)roots.add(chosen.getInt(i));}
                else{Set<Integer> children=new HashSet<>();for(int i=0;i<nodes.length();i++){JSONArray c=nodes.getJSONObject(i).optJSONArray("children");if(c!=null)for(int j=0;j<c.length();j++)children.add(c.getInt(j));}for(int i=0;i<nodes.length();i++)if(!children.contains(i))roots.add(i);}
                for(int index:roots)node(index,identity(),new HashSet<>(),0,root);
            }else {JSONArray meshes=json.getJSONArray("meshes");for(int i=0;i<meshes.length();i++)mesh(i,identity(),root);}
            if(primitives.isEmpty()||vertices==0)throw new IOException("No supported triangle geometry is present. Lines/points/compressed/sparse geometry require another viewer/editor.");
            float span=0;float[] center=new float[3];for(int i=0;i<3;i++){span=Math.max(span,maximum[i]-minimum[i]);center[i]=minimum[i]+(maximum[i]-minimum[i])/2;}
            if(!Float.isFinite(span)||span<=0)throw new IOException("Model has invalid/zero geometry bounds.");float scale=2/span;
            for(Primitive p:primitives)for(int i=0;i<p.count;i++)for(int axis=0;axis<3;axis++)p.vertices.put(i*8+axis,(p.vertices.get(i*8+axis)-center[axis])*scale);
            String note="Static glTF geometry · base-colour textures · drag to orbit / pinch to zoom. Advanced PBR, morph targets, skin deformation and animation are not simulated.";
            return new Model(primitives,images,vertices/3,note);
        }catch(JSONException|IndexOutOfBoundsException|IllegalArgumentException e){throw new IOException("Invalid/unsupported glTF geometry; preview was not fabricated.");}
    }
    private void check()throws IOException{if(Thread.currentThread().isInterrupted())throw new IOException("Preview loading stopped.");}
    private static int le(byte[] b,int at){return (b[at]&255)|((b[at+1]&255)<<8)|((b[at+2]&255)<<16)|((b[at+3]&255)<<24);}
    private byte[] resource(String uri,File root,int max)throws IOException {
        if(uri.startsWith("data:")){int comma=uri.indexOf(',');if(comma<0||!uri.substring(0,comma).matches("data:(application/octet-stream|application/gltf-buffer|image/png|image/jpeg|image/webp);base64"))throw new IOException("Unsupported embedded preview resource.");return decode64(uri.substring(comma+1),max);}
        try{URI u=new URI(uri);if(u.isAbsolute()||u.getRawAuthority()!=null||u.getQuery()!=null||u.getFragment()!=null)throw new IOException("Preview never fetches external model resources.");String name=URLDecoder.decode(uri.replace("+","%2B"),"UTF-8");AssetImporter.path(name);File file=new File(folder,name).getAbsoluteFile();if(!file.equals(file.getCanonicalFile())||!file.getCanonicalPath().startsWith(root.getPath()+File.separator))throw new IOException("Preview resource leaves the approved asset folder.");return AiWorkspace.read(file,max);}catch(URISyntaxException e){throw new IOException("Invalid preview resource URI.");}
    }
    static byte[] decode64(String text,int max)throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();int bits=0,count=0;boolean padded=false;
        for(int i=0;i<text.length();i++){char c=text.charAt(i);if(c=='\r'||c=='\n')continue;if(c=='='){padded=true;continue;}if(padded)throw new IOException("Invalid embedded base64 padding.");int v=c>='A'&&c<='Z'?c-'A':c>='a'&&c<='z'?c-'a'+26:c>='0'&&c<='9'?c-'0'+52:c=='+'?62:c=='/'?63:-1;if(v<0)throw new IOException("Invalid embedded base64 data.");bits=(bits<<6)|v;count+=6;if(count>=8){count-=8;if(out.size()>=max)throw new IOException("Embedded resource exceeds the preview limit.");out.write((bits>>count)&255);}}
        if(count>=6)throw new IOException("Incomplete embedded base64 data.");return out.toByteArray();
    }
    private static float[] identity(){float[] m=new float[16];for(int i=0;i<4;i++)m[i*5]=1;return m;}
    private static float[] multiply(float[] a,float[] b){float[] out=new float[16];for(int col=0;col<4;col++)for(int row=0;row<4;row++)for(int k=0;k<4;k++)out[col*4+row]+=a[k*4+row]*b[col*4+k];return out;}
    private static float number(JSONArray a,int index,float fallback)throws JSONException,IOException{if(a==null)return fallback;double v=a.getDouble(index);if(!Double.isFinite(v)||Math.abs(v)>1e12)throw new IOException("Non-finite/extreme model coordinates.");return (float)v;}
    private float[] transform(JSONObject n)throws JSONException,IOException {
        JSONArray explicit=n.optJSONArray("matrix");if(explicit!=null){if(explicit.length()!=16)throw new IOException("Invalid node matrix.");float[] m=new float[16];for(int i=0;i<16;i++)m[i]=number(explicit,i,0);return m;}
        JSONArray t=n.optJSONArray("translation"),s=n.optJSONArray("scale"),r=n.optJSONArray("rotation");float x=number(r,0,0),y=number(r,1,0),z=number(r,2,0),w=number(r,3,1);float length=(float)Math.sqrt(x*x+y*y+z*z+w*w);if(!Float.isFinite(length)||length<1e-12)throw new IOException("Invalid node rotation.");x/=length;y/=length;z/=length;w/=length;
        float[] m=identity();m[0]=1-2*y*y-2*z*z;m[1]=2*x*y+2*z*w;m[2]=2*x*z-2*y*w;m[4]=2*x*y-2*z*w;m[5]=1-2*x*x-2*z*z;m[6]=2*y*z+2*x*w;m[8]=2*x*z+2*y*w;m[9]=2*y*z-2*x*w;m[10]=1-2*x*x-2*y*y;
        for(int col=0;col<3;col++)for(int row=0;row<3;row++)m[col*4+row]*=number(s,col,1);m[12]=number(t,0,0);m[13]=number(t,1,0);m[14]=number(t,2,0);return m;
    }
    private void node(int index,float[] parent,Set<Integer> path,int depth,File root)throws IOException,JSONException {
        check();if(depth>64||++visits>1024||!path.add(index))throw new IOException("Cyclic/oversized preview node graph.");JSONObject node=json.getJSONArray("nodes").getJSONObject(index);float[] world=multiply(parent,transform(node));if(node.has("mesh"))mesh(node.getInt("mesh"),world,root);JSONArray children=node.optJSONArray("children");if(children!=null){if(children.length()>512)throw new IOException("Too many child nodes.");for(int i=0;i<children.length();i++)node(children.getInt(i),world,path,depth+1,root);}path.remove(index);
    }
    private final class Accessor {
        final byte[] data;final int offset,stride,components,type,count,bytes;final boolean normalized;
        Accessor(int index,String shape)throws IOException,JSONException {
            JSONObject a=json.getJSONArray("accessors").getJSONObject(index);if(a.has("sparse")||!a.has("bufferView"))throw new IOException("Sparse/compressed accessors need the native editor.");if(!a.getString("type").equals(shape))throw new IOException("Invalid preview accessor shape.");components=shape.equals("VEC3")?3:shape.equals("VEC2")?2:1;type=a.getInt("componentType");bytes=type==5126||type==5125?4:type==5123||type==5122?2:type==5121||type==5120?1:0;if(bytes==0)throw new IOException("Unsupported accessor component type.");count=a.getInt("count");if(count<0||count>MAX_VERTICES)throw new IOException("Accessor exceeds the mobile preview budget.");normalized=a.optBoolean("normalized",false);JSONObject view=json.getJSONArray("bufferViews").getJSONObject(a.getInt("bufferView"));if(view.has("extensions")&&view.getJSONObject("extensions").has("EXT_meshopt_compression"))throw new IOException("Meshopt-compressed buffers are not decoded by this preview.");data=buffers.get(view.getInt("buffer"));long base=view.optLong("byteOffset",0),start=a.optLong("byteOffset",0),length=view.getLong("byteLength");stride=view.optInt("byteStride",components*bytes);if(stride<components*bytes||stride>256||base<0||start<0||length<0||base+length>data.length||start+(count==0?0:(long)(count-1)*stride+components*bytes)>length)throw new IOException("Accessor leaves its declared buffer view.");offset=(int)(base+start);
        }
        float value(int index,int component)throws IOException {if(index<0||index>=count)throw new IOException("Index leaves the position accessor.");int p=offset+index*stride+component*bytes;double v;
            if(type==5126)v=Float.intBitsToFloat(le(data,p));else if(type==5125)v=le(data,p)&0xffffffffL;else if(type==5123)v=(data[p]&255)|((data[p+1]&255)<<8);else if(type==5122)v=(short)((data[p]&255)|((data[p+1]&255)<<8));else if(type==5121)v=data[p]&255;else v=data[p];
            if(normalized){if(type==5121)v/=255;else if(type==5123)v/=65535;else if(type==5120)v=Math.max(-1,v/127);else if(type==5122)v=Math.max(-1,v/32767);}
            if(!Double.isFinite(v)||Math.abs(v)>1e12)throw new IOException("Invalid preview vertex data.");return (float)v;
        }
        int index(int i)throws IOException {if(type!=5121&&type!=5123&&type!=5125||normalized)throw new IOException("Invalid triangle index component type.");int p=offset+i*stride;long value=type==5125?(le(data,p)&0xffffffffL):type==5123?(data[p]&255)|((data[p+1]&255)<<8):(data[p]&255);if(value>Integer.MAX_VALUE)throw new IOException("Triangle index exceeds preview limits.");return (int)value;}
    }
    private void mesh(int index,float[] world,File root)throws IOException,JSONException {
        JSONArray list=json.getJSONArray("meshes").getJSONObject(index).getJSONArray("primitives");if(list.length()>128||primitives.size()+list.length()>256)throw new IOException("Too many mesh primitives.");
        for(int part=0;part<list.length();part++) {
            check();JSONObject p=list.getJSONObject(part);if(p.optInt("mode",4)!=4)continue;if(p.has("extensions")&&p.getJSONObject("extensions").has("KHR_draco_mesh_compression"))throw new IOException("Draco-compressed geometry needs the native editor.");JSONObject attributes=p.getJSONObject("attributes");Accessor positions=new Accessor(attributes.getInt("POSITION"),"VEC3"),normals=attributes.has("NORMAL")?new Accessor(attributes.getInt("NORMAL"),"VEC3"):null,uv=attributes.has("TEXCOORD_0")?new Accessor(attributes.getInt("TEXCOORD_0"),"VEC2"):null,indices=p.has("indices")?new Accessor(p.getInt("indices"),"SCALAR"):null;
            int count=indices==null?positions.count:indices.count;if(count%3!=0||count==0)throw new IOException("Incomplete triangle primitive.");if(vertices+count>MAX_VERTICES)throw new IOException("Model exceeds 200,000 preview triangles. The full asset can still be inspected in the native editor.");float[] values=new float[count*8];float[] normalMatrix=normalMatrix(world);
            for(int v=0;v<count;v++){if((v&1023)==0)check();int source=indices==null?v:indices.index(v);float x=positions.value(source,0),y=positions.value(source,1),z=positions.value(source,2);for(int axis=0;axis<3;axis++){float value=world[axis]*x+world[4+axis]*y+world[8+axis]*z+world[12+axis];if(!Float.isFinite(value)||Math.abs(value)>1e12)throw new IOException("Invalid transformed model bounds.");values[v*8+axis]=value;minimum[axis]=Math.min(minimum[axis],value);maximum[axis]=Math.max(maximum[axis],value);}if(normals!=null){float nx=normals.value(source,0),ny=normals.value(source,1),nz=normals.value(source,2);values[v*8+3]=normalMatrix[0]*nx+normalMatrix[3]*ny+normalMatrix[6]*nz;values[v*8+4]=normalMatrix[1]*nx+normalMatrix[4]*ny+normalMatrix[7]*nz;values[v*8+5]=normalMatrix[2]*nx+normalMatrix[5]*ny+normalMatrix[8]*nz;normalize(values,v*8+3);}if(uv!=null){values[v*8+6]=uv.value(source,0);values[v*8+7]=uv.value(source,1);}}
            if(normals==null)for(int i=0;i<count;i+=3){int a=i*8,b=(i+1)*8,c=(i+2)*8;float x=values[b]-values[a],y=values[b+1]-values[a+1],z=values[b+2]-values[a+2],u=values[c]-values[a],v=values[c+1]-values[a+1],w=values[c+2]-values[a+2];values[a+3]=y*w-z*v;values[a+4]=z*u-x*w;values[a+5]=x*v-y*u;normalize(values,a+3);for(int n=1;n<3;n++)System.arraycopy(values,a+3,values,(i+n)*8+3,3);}
            float[] color={0.82f,0.82f,0.8f,1};int texture=-1;JSONArray materials=json.optJSONArray("materials");if(materials!=null&&p.has("material")){JSONObject m=materials.getJSONObject(p.getInt("material")),pbr=m.optJSONObject("pbrMetallicRoughness");if(pbr!=null){JSONArray factor=pbr.optJSONArray("baseColorFactor");if(factor!=null)for(int i=0;i<4;i++)color[i]=Math.max(0,Math.min(1,number(factor,i,1)));JSONObject tex=pbr.optJSONObject("baseColorTexture");if(uv!=null&&tex!=null&&tex.optInt("texCoord",0)==0)texture=image(json.getJSONArray("textures").getJSONObject(tex.getInt("index")).getInt("source"),root);}}
            primitives.add(new Primitive(values,texture,color));vertices+=count;
        }
    }
    private static void normalize(float[] a,int p){float length=(float)Math.sqrt((double)a[p]*a[p]+(double)a[p+1]*a[p+1]+(double)a[p+2]*a[p+2]);if(!Float.isFinite(length)||length<1e-15){a[p]=0;a[p+1]=1;a[p+2]=0;}else for(int i=0;i<3;i++)a[p+i]/=length;}
    private static float[] normalMatrix(float[] m){float a=m[0],b=m[4],c=m[8],d=m[1],e=m[5],f=m[9],g=m[2],h=m[6],i=m[10];float[] n={e*i-f*h,c*h-b*i,b*f-c*e,f*g-d*i,a*i-c*g,c*d-a*f,d*h-e*g,b*g-a*h,a*e-b*d};float determinant=a*n[0]+b*n[3]+c*n[6];if(Math.abs(determinant)<1e-20)return new float[]{1,0,0,0,1,0,0,0,1};for(int j=0;j<9;j++)n[j]/=determinant;return n;}
    private int image(int source,File root)throws IOException,JSONException {
        if(loadedImages.containsKey(source))return loadedImages.get(source);if(images.size()>=MAX_TEXTURES)throw new IOException("Preview exceeds 16 base-colour textures.");JSONObject image=json.getJSONArray("images").getJSONObject(source);byte[] bytes;
        if(image.has("uri"))bytes=resource(image.getString("uri"),root,8*1024*1024);else{JSONObject view=json.getJSONArray("bufferViews").getJSONObject(image.getInt("bufferView"));byte[] buffer=buffers.get(view.getInt("buffer"));long start=view.optLong("byteOffset",0),size=view.getLong("byteLength");if(start<0||size<=0||size>8*1024*1024||start+size>buffer.length)throw new IOException("Invalid embedded preview texture bounds.");bytes=Arrays.copyOfRange(buffer,(int)start,(int)(start+size));}
        imageBytes+=bytes.length;if(imageBytes>16*1024*1024)throw new IOException("Encoded preview textures exceed 16 MiB.");int result=images.size();images.add(bytes);loadedImages.put(source,result);return result;
    }
}
