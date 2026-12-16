package com.olgun.akillikarikatur;

import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

public class MediaFileProvider extends ContentProvider {
    public static final String AUTH="com.olgun.akillikarikatur.media";
    public static Uri uri(File f){return Uri.parse("content://"+AUTH+"/"+Uri.encode(f.getName()));}
    public static File folder(Context c){File f=new File(c.getCacheDir(),"media"); f.mkdirs(); return f;}
    private File file(Uri uri) throws FileNotFoundException {
        if(uri.getPathSegments().size()!=1)throw new FileNotFoundException();
        String n=uri.getLastPathSegment();if(n==null||!n.matches("[A-Za-z0-9_.-]+")||n.equals(".")||n.equals(".."))throw new FileNotFoundException();
        return new File(folder(getContext()),n);
    }
    public boolean onCreate(){return true;}
    public String getType(Uri uri){String n=uri.getLastPathSegment();return n!=null&&n.endsWith(".mp4")?"video/mp4":n!=null&&n.endsWith(".png")?"image/png":"image/jpeg";}
    public Cursor query(Uri uri,String[] proj,String s,String[] args,String sort){
        try{File f=file(uri);String[] columns=proj!=null?proj:new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};MatrixCursor c=new MatrixCursor(columns);Object[] row=new Object[columns.length];for(int i=0;i<columns.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(columns[i]))row[i]=f.getName();else if(OpenableColumns.SIZE.equals(columns[i]))row[i]=f.length();}c.addRow(row);return c;}catch(Exception e){return null;}
    }
    public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {File f=file(uri);if(!mode.equals("r")&&!f.getName().startsWith("capture_"))throw new FileNotFoundException("Read only");return ParcelFileDescriptor.open(f,ParcelFileDescriptor.parseMode(mode));}
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
