package com.reqal.manager;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Original, scalable two-tone controller illustration. */
final class Dial extends View {
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path body = new Path();
  private static final int ink=0xff161717, paper=0xffe6e1d5, orange=0xffff7037;
  Dial(Context c) {
    super(c);
    body.moveTo(-64,-39); body.lineTo(64,-39);
    body.cubicTo(92,-39,97,-9,103,34);
    body.cubicTo(108,68,87,74,70,55);
    body.lineTo(46,30); body.lineTo(-46,30); body.lineTo(-70,55);
    body.cubicTo(-87,74,-108,68,-103,34);
    body.cubicTo(-97,-9,-92,-39,-64,-39); body.close();
  }
  void rect(Canvas c,float x,float y,float w,float h,float r,int color){
    p.setColor(color); c.drawRoundRect(x,y,x+w,y+h,r,r,p);
  }
  void dot(Canvas c,float x,float y,float r,int color){
    p.setColor(color); c.drawCircle(x,y,r,p);
  }
  protected void onDraw(Canvas c) {
    float k=Math.min(getWidth()/352f,getHeight()/183f);
    c.translate(getWidth()/2f,getHeight()/2f); c.scale(k,k);
    for(int a=-21;a<=21;a++)for(int b=-10;b<=10;b++)
      dot(c,a*8,b*8,Math.max(.48f,1.4f-.038f*Math.abs(a)),0xff424442);
    c.rotate(-12);
    for(int i=-5;i<=5;i++) {
      float length=156-Math.abs(i*6);
      rect(c,-length,i*10,length*2,6,0,orange);
    }
    c.translate(0,-11);
    for(int i:new int[]{-1,1}) {
      rect(c,61*i-21,-45,42,16,7,ink);
      rect(c,61*i-18,-43,36,9,5,0xff686a67);
    }
    c.save(); c.translate(0,6); p.setColor(ink); c.drawPath(body,p); c.restore();
    p.setColor(paper); c.drawPath(body,p);
    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(ink);
    c.drawPath(body,p);p.setStyle(Paint.Style.FILL);
    dot(c,-62,-5,25,0xffcbc6bc);
    rect(c,-80,-11,36,12,2,ink); rect(c,-68,-23,12,36,2,ink);
    dot(c,-62,-5,4,0xff343735);
    for(int i=0;i<4;i++){
      float x=62+(i==0?13:i==2?-13:0), y=-5+(i==1?13:i==3?-13:0);
      dot(c,x,y+1,9,ink); dot(c,x,y-1,7.5f,i<2?orange:0xff414341);
    }
    for(int i:new int[]{-1,1}){
      float x=27*i;
      dot(c,x,16,17,paper); dot(c,x,16,14,ink);
      dot(c,x,14,11,0xff525451);dot(c,x,14,8,0xff30312f);
      rect(c,i*17-5,-15,10,4,2,ink);
      for(int j=0;j<5;j++) rect(c,80*i-7,19+3*j,14,1,0,0xff928d83);
    }
    dot(c,0,-14,8,ink);dot(c,0,-14,5,orange);
    for(int j=-2;j<=2;j++)dot(c,j*3,3,1,ink);
  }
}
