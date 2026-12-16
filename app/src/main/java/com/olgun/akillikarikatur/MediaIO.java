package com.olgun.akillikarikatur;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.io.*;

public final class MediaIO {
    public static Bitmap decode(Context c,Uri u,int limit)throws IOException{
        if(Build.VERSION.SDK_INT>=28)return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(),u),(d,i,s)->{
            int w=i.getSize().getWidth(),h=i.getSize().getHeight();float scale=Math.min(1f,limit/(float)Math.max(w,h));
            d.setTargetSize(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB));
        });
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=c.getContentResolver().openInputStream(u)){BitmapFactory.decodeStream(in,null,o);}
        o.inJustDecodeBounds=false;o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>limit*2)o.inSampleSize*=2;
        Bitmap b;try(InputStream in=c.getContentResolver().openInputStream(u)){b=BitmapFactory.decodeStream(in,null,o);}if(b==null)throw new IOException("Resim açılamadı");
        int orientation=1;try(InputStream in=c.getContentResolver().openInputStream(u)){orientation=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);}catch(Exception ignored){}
        Matrix m=new Matrix();if(orientation==2)m.setScale(-1,1);if(orientation==3)m.setRotate(180);if(orientation==4)m.setScale(1,-1);if(orientation==5){m.setRotate(90);m.postScale(-1,1);}if(orientation==6)m.setRotate(90);if(orientation==7){m.setRotate(-90);m.postScale(-1,1);}if(orientation==8)m.setRotate(-90);
        if(!m.isIdentity()){Bitmap r=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);if(r!=b)b.recycle();b=r;}
        float scale=Math.min(1f,limit/(float)Math.max(b.getWidth(),b.getHeight()));if(scale<1){Bitmap r=Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*scale)),Math.max(1,Math.round(b.getHeight()*scale)),true);if(r!=b)b.recycle();b=r;}return b;
    }
    public static Uri publish(Context c,File f,boolean video)throws IOException{
        if(Build.VERSION.SDK_INT<29)return MediaFileProvider.uri(f);
        ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,f.getName());v.put(MediaStore.MediaColumns.MIME_TYPE,video?"video/mp4":"image/png");v.put(MediaStore.MediaColumns.RELATIVE_PATH,(video?"Movies":"Pictures")+"/ResimEfekt");v.put(MediaStore.MediaColumns.IS_PENDING,1);
        Uri u=c.getContentResolver().insert(video?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);
        if(u==null)throw new IOException("Depolama");
        try{try(InputStream in=new FileInputStream(f);OutputStream out=c.getContentResolver().openOutputStream(u)){if(out==null)throw new IOException("Depolama");copy(in,out);}v.clear();v.put(MediaStore.MediaColumns.IS_PENDING,0);c.getContentResolver().update(u,v,null,null);return u;}
        catch(Exception e){c.getContentResolver().delete(u,null,null);throw new IOException(e);}
    }
    public static void copy(InputStream in,OutputStream out)throws IOException{byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
    public static void share(Activity a,Uri u,String mime){Intent i=new Intent(Intent.ACTION_SEND);i.setType(mime);i.putExtra(Intent.EXTRA_STREAM,u);i.setClipData(ClipData.newUri(a.getContentResolver(),"Resim Efekt",u));i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);a.startActivity(Intent.createChooser(i,"Paylaş"));}
}
