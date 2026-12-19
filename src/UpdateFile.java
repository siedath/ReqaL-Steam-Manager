package com.reqal.manager;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;

public final class UpdateFile extends ContentProvider {
  static final Uri URI=Uri.parse("content://com.reqal.manager.update/verified.apk");
  public boolean onCreate(){return true;}
  public String getType(Uri uri){return URI.equals(uri)?"application/vnd.android.package-archive":null;}
  public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException {
    if(!URI.equals(uri)||!"r".equals(mode))throw new FileNotFoundException();
    return ParcelFileDescriptor.open(new File(getContext().getCacheDir(),"verified.apk"),ParcelFileDescriptor.MODE_READ_ONLY);
  }
  public Cursor query(Uri u,String[] cols,String selection,String[] args,String order){
    if(!URI.equals(u))return null;
    MatrixCursor cursor=new MatrixCursor(new String[]{"_display_name","_size"});
    cursor.addRow(new Object[]{"ReqaL.apk",new File(getContext().getCacheDir(),"verified.apk").length()});
    return cursor;
  }
  public int delete(Uri u,String s,String[] args){throw new UnsupportedOperationException();}
  public int update(Uri u,ContentValues v,String s,String[] args){throw new UnsupportedOperationException();}
  public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
}
