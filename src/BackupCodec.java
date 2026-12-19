package com.reqal.manager;

import java.io.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.util.*;

final class BackupCodec {
  static final int LIMIT=4000000;
  static boolean allowed(String k) {
    return k.matches("ms|covers|compact|order|p[0-9]+|(?:goal|played|won)[.][0-9]+|(?:day|dailyGame[.][0-9]+)[.][0-9]{4}-[0-9]{2}-[0-9]{2}");
  }
  static byte[] crypt(boolean encrypt,char[] password,byte[] input)throws Exception {
    if(input.length>LIMIT || (!encrypt && input.length<48)) throw new IOException();
    byte[] header=new byte[32];
    if(encrypt) {
      new SecureRandom().nextBytes(header);
      header[0]='R';header[1]='Q';header[2]='L';header[3]=1;
    } else {
      System.arraycopy(input,0,header,0,32);
      if(header[0]!='R'||header[1]!='Q'||header[2]!='L'||header[3]!=1)throw new IOException();
    }
    PBEKeySpec spec=new PBEKeySpec(password,Arrays.copyOfRange(header,4,20),600000,256);
    byte[] key=null;
    try {
      key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
      Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(encrypt?Cipher.ENCRYPT_MODE:Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,header,20,12));
      cipher.updateAAD(header);
      if(!encrypt)return cipher.doFinal(input,32,input.length-32);
      byte[] body=cipher.doFinal(input);
      if(body.length+32>LIMIT)throw new IOException();
      byte[] result=Arrays.copyOf(header,body.length+32);
      System.arraycopy(body,0,result,32,body.length);return result;
    } finally {spec.clearPassword();Arrays.fill(password,'\0');if(key!=null)Arrays.fill(key,(byte)0);}
  }
  static byte[] read(InputStream in)throws IOException {
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    byte[] buf=new byte[8192];
    for(int n;(n=in.read(buf))!=-1;){
      if(out.size()+n>LIMIT)throw new IOException();
      out.write(buf,0,n);
    }
    return out.toByteArray();
  }
}
