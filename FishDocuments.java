package com.studyplanner.fish;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.util.Base64;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.*;
import com.getcapacitor.annotation.*;
import java.io.*;
import java.util.UUID;
@CapacitorPlugin(name="FishDocuments")
public class FishDocuments extends Plugin {
 @PluginMethod public void pick(PluginCall call) {
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("*/*"); i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","application/msword","application/vnd.openxmlformats-officedocument.wordprocessingml.document","application/octet-stream","image/*"}); i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  startActivityForResult(call,i,"picked");
 }
 @ActivityCallback private void picked(PluginCall call, ActivityResult result) {
  if(call==null)return; if(result.getResultCode()!=Activity.RESULT_OK||result.getData()==null){JSObject o=new JSObject();o.put("cancelled",true);call.resolve(o);return;}
  Uri uri=result.getData().getData(); if(uri==null){call.reject("未取得文件");return;}
  new Thread(()->{File out=null;try{
   String name="";try(Cursor c=getContext().getContentResolver().query(uri,null,null,null,null)){if(c!=null&&c.moveToFirst()){int n=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(n>=0)name=c.getString(n);}}
   if(name==null||name.isEmpty())name="学习资料"; if(name.matches(".*%[0-9a-fA-F]{2}.*"))try{name=java.net.URLDecoder.decode(name.replace("+","%2B"),"UTF-8");}catch(Exception ignored){} String mime=getContext().getContentResolver().getType(uri); String lower=name.toLowerCase(java.util.Locale.ROOT);
   if(!lower.endsWith(".pdf")&&!lower.endsWith(".docx")&&!lower.endsWith(".doc")&&!lower.matches(".*\\.(jpg|jpeg|png|webp|gif|bmp|avif)$")){if("application/pdf".equals(mime))name+=".pdf";else if("application/msword".equals(mime))name+=".doc";else if("application/vnd.openxmlformats-officedocument.wordprocessingml.document".equals(mime))name+=".docx";else if(mime!=null&&mime.matches("image/(jpeg|png|webp|gif|bmp|avif)"))name+="."+mime.substring(6);else throw new IOException("请选择 Word、PDF 或图片文件");}
   String id=UUID.randomUUID().toString();out=new File(getContext().getCacheDir(),"fishdoc-"+id);long size=0; java.util.zip.CRC32 crc=new java.util.zip.CRC32(); java.security.MessageDigest sha=java.security.MessageDigest.getInstance("SHA-256");
   try(InputStream in=getContext().getContentResolver().openInputStream(uri);OutputStream os=new FileOutputStream(out)){if(in==null)throw new IOException("无法打开文件");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){if(n==0)continue;crc.update(b,0,n);sha.update(b,0,n);size+=n;if(size>100L*1024*1024)throw new IOException("单文件暂限100 MB");os.write(b,0,n);}}
   if(size==0)throw new IOException("文件为空");JSObject o=new JSObject();o.put("id",id);o.put("name",name);o.put("size",size);o.put("crc32",Long.toHexString(crc.getValue()));StringBuilder hex=new StringBuilder();for(byte v:sha.digest())hex.append(String.format(java.util.Locale.ROOT,"%02x",v & 255));o.put("sha256",hex.toString());o.put("protocol", "3.4.17");call.resolve(o);
  }catch(Exception e){if(out!=null)out.delete();call.reject("读取原文件失败："+e.getMessage());}}).start();
 }
 private File file(PluginCall c)throws IOException{String id=c.getString("id","");if(!id.matches("[0-9a-f-]{36}"))throw new IOException("无效文件编号");return new File(getContext().getCacheDir(),"fishdoc-"+id);}
 @PluginMethod public void chunk(PluginCall c){try(RandomAccessFile f=new RandomAccessFile(file(c),"r")){long offset=Long.parseLong(c.getString("offset","-1"));if(offset<0||offset>f.length())throw new IOException("无效偏移");f.seek(offset);byte[] b=new byte[(int)Math.min(65536,f.length()-offset)];f.readFully(b);JSObject o=new JSObject();o.put("offset",offset);o.put("length",b.length);o.put("data",Base64.encodeToString(b,Base64.NO_WRAP));c.resolve(o);}catch(Exception e){c.reject(e.getMessage());}}
 @PluginMethod public void release(PluginCall c){try{file(c).delete();c.resolve();}catch(Exception e){c.reject(e.getMessage());}}
}
