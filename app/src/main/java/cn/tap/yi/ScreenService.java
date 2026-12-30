package cn.tap.yi;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.hardware.display.*;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.*;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import com.google.mlkit.nl.translate.Translator;
import java.util.*;
import static cn.tap.yi.Ui.*;

public class ScreenService extends Service {
    static volatile boolean active;
    private final Handler main=new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private Ui u;
    private TextView bubble;
    private View panel;
    private WindowManager.LayoutParams pos;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private Translator translator;
    private TextRecognizer ocr;
    private boolean busy,dead;
    private int width,height;
    private final Runnable timeout=()->fail("未获取到画面，请返回应用重新开启共享");
    public IBinder onBind(Intent i){return null;}
    public int onStartCommand(Intent i,int flags,int startId){
        if(i==null || "stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        if(active)return START_NOT_STICKY;
        try{
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("screen","屏幕翻译",NotificationManager.IMPORTANCE_LOW));
            PendingIntent end=PendingIntent.getService(this,1,new Intent(this,ScreenService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
            startForeground(1,new Notification.Builder(this,"screen").setSmallIcon(R.drawable.icon)
                .setContentTitle("点译 · 屏幕共享中").setContentText("点按悬浮球翻译，长按停止")
                .setOngoing(true).addAction(new Notification.Action.Builder(R.drawable.icon,"停止",end).build()).build());
            Intent grant=i.getParcelableExtra("grant");
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,grant);
            projection.registerCallback(new MediaProjection.Callback(){
                public void onStop(){stopSelf();}
                public void onCapturedContentResize(int w,int h){if(w>0&&h>0){width=w;height=h;}}
            },main);
            wm=getSystemService(WindowManager.class);u=new Ui(this);
            measureScreen();
            ocr=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            translator=translator();
            attachBubble();active=true;
        }catch(Exception e){message("启动失败，请检查悬浮窗权限并重新授权");stopSelf();}
        return START_NOT_STICKY;
    }
    private void measureScreen(){
        DisplayMetrics m=new DisplayMetrics();wm.getDefaultDisplay().getRealMetrics(m);
        width=m.widthPixels;height=m.heightPixels;
    }
    public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        if(!active)return;
        measureScreen();pos.x=u.dp(12);pos.y=u.dp(150);
        if(panel!=null)closePanel();
        wm.updateViewLayout(bubble,pos);
    }
    private WindowManager.LayoutParams window(int w,int h){
        return new WindowManager.LayoutParams(w,h,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
    }
    private void attachBubble(){
        bubble=u.label(null,"译",22,WHITE);
        bubble.setBackground(u.bg(GREEN,28));bubble.setGravity(Gravity.CENTER);
        bubble.setContentDescription("点按翻译，长按停止");
        pos=window(u.dp(52),u.dp(52));pos.gravity=Gravity.TOP|Gravity.RIGHT;
        pos.x=u.dp(12);pos.y=u.dp(150);
        bubble.setOnClickListener(v->capture());
        bubble.setOnTouchListener(new View.OnTouchListener(){
            float x,y;int startX,startY;boolean moved;
            public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        x=e.getRawX();y=e.getRawY();startX=pos.x;startY=pos.y;moved=false;break;
                    case MotionEvent.ACTION_MOVE:
                        float dx=e.getRawX()-x,dy=e.getRawY()-y;
                        if(Math.hypot(dx,dy)>u.dp(7))moved=true;
                        if(moved){
                            DisplayMetrics m=getResources().getDisplayMetrics();
                            pos.x=Math.max(0,Math.min(m.widthPixels-pos.width,startX-(int)dx));
                            pos.y=Math.max(0,Math.min(m.heightPixels-pos.height,startY+(int)dy));
                            wm.updateViewLayout(v,pos);
                        }break;
                    case MotionEvent.ACTION_UP:
                        if(!moved){
                            if(e.getEventTime()-e.getDownTime()>600)stopSelf();
                            else v.performClick();
                        }break;
                }return true;
            }
        });
        wm.addView(bubble,pos);
    }
    private void capture(){
        if(busy||dead)return;
        busy=true;bubble.setVisibility(View.INVISIBLE);
        main.postDelayed(()->{
            try{
                float scale=Math.min(1f,2400f/Math.max(width,height));
                int w=Math.round(width*scale),h=Math.round(height*scale);
                int dpi=getResources().getDisplayMetrics().densityDpi;
                reader=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);
                reader.setOnImageAvailableListener(this::read,main);
                if(display==null){
                    display=projection.createVirtualDisplay("TapYi",w,h,dpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                        reader.getSurface(),null,main);
                }else{
                    display.resize(w,h,dpi);
                    display.setSurface(reader.getSurface());
                }
                main.postDelayed(timeout,4500);
            }catch(Exception e){fail("无法获取画面，请重新开启屏幕共享");}
        },180);
    }
    // Keep one virtual display for the session, with no output surface between taps.
    private void detach(){
        main.removeCallbacks(timeout);
        if(reader!=null){
            try{if(display!=null)display.setSurface(null);}catch(RuntimeException ignored){}
            reader.close();reader=null;
        }
    }
    private void read(ImageReader source){
        if(source!=reader||dead)return;
        Bitmap frame;
        try(Image image=source.acquireLatestImage()){
            if(image==null)return;
            Image.Plane plane=image.getPlanes()[0];
            int stride=plane.getRowStride()/plane.getPixelStride();
            Bitmap raw=Bitmap.createBitmap(stride,image.getHeight(),Bitmap.Config.ARGB_8888);
            java.nio.ByteBuffer pixels=plane.getBuffer();
            if(pixels.remaining()<raw.getByteCount()){
                // Some devices omit row padding after the last pixel.
                java.nio.ByteBuffer padded=java.nio.ByteBuffer.allocateDirect(raw.getByteCount());
                padded.put(pixels);padded.rewind();pixels=padded;
            }
            raw.copyPixelsFromBuffer(pixels);
            frame=Bitmap.createBitmap(raw,0,0,image.getWidth(),image.getHeight());
            if(raw!=frame)raw.recycle();
        }catch(Exception e){fail("读取失败，请换一个页面再试");return;}
        detach();bubble.setText("…");bubble.setVisibility(View.VISIBLE);
        ocr.process(InputImage.fromBitmap(frame,0)).addOnCompleteListener(task->{
            frame.recycle();if(dead)return;
            if(!task.isSuccessful()){fail("文字识别失败，请重试");return;}
            ArrayList<String> blocks=new ArrayList<>();
            for(Text.TextBlock b:task.getResult().getTextBlocks()){
                String s=b.getText().trim();
                if(English.accept(s))blocks.add(s);
            }
            if(blocks.isEmpty()){fail("未识别到英文，或该页面限制截屏");return;}
            translate(blocks,new ArrayList<>());
        });
    }
    private void translate(List<String> src,List<String> zh){
        if(dead)return;
        if(zh.size()==src.size()){show(src,zh);return;}
        translator.translate(src.get(zh.size())).addOnCompleteListener(t->{
            if(dead)return;
            if(!t.isSuccessful()){fail("翻译失败，请停止共享后重新准备模型");return;}
            zh.add(t.getResult());translate(src,zh);
        });
    }
    private void show(List<String> src,List<String> zh){
        bubble.setVisibility(View.INVISIBLE);
        LinearLayout card=u.box(16,WHITE);
        LinearLayout row=u.box(0,WHITE);row.setOrientation(LinearLayout.HORIZONTAL);
        String[] labels={"收起","复制中文","停止"};
        for(int i=0;i<3;i++){
            int index=i;
            TextView btn=u.button(row,labels[i],i==1,v->{
                if(index==0)closePanel();
                if(index==1){
                    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("译文",String.join("\n\n",zh)));
                    ((TextView)v).setText("已复制");
                }
                if(index==2)stopSelf();
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,u.dp(44),i==1?1.4f:1f);
            lp.setMargins(u.dp(3),0,u.dp(3),u.dp(8));btn.setLayoutParams(lp);
        }
        card.addView(row,-1,-2);
        u.label(card,"由 Google 翻译  ·  机器翻译仅供参考",12,GRAY);
        ScrollView sc=new ScrollView(this);
        LinearLayout body=u.box(4,WHITE);sc.addView(body);
        card.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        for(int i=0;i<src.size();i++){
            u.label(body,zh.get(i),19,INK);
            u.label(body,src.get(i),14,GRAY);
            View line=new View(this);line.setBackgroundColor(MINT);
            body.addView(line,-1,u.dp(1));
        }
        DisplayMetrics m=getResources().getDisplayMetrics();
        WindowManager.LayoutParams lp=window(Math.min(m.widthPixels-u.dp(24),u.dp(540)),(int)(m.heightPixels*.72));
        lp.gravity=Gravity.CENTER;
        try{wm.addView(card,lp);panel=card;}
        catch(RuntimeException e){message("无法显示译文，请检查悬浮窗权限");stopSelf();}
    }
    private void closePanel(){
        if(panel!=null){wm.removeView(panel);panel=null;}
        busy=false;bubble.setText("译");bubble.setVisibility(View.VISIBLE);
    }
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void fail(String msg){
        if(dead)return;
        detach();closePanel();message(msg);
    }
    public void onDestroy(){
        dead=true;active=false;
        main.removeCallbacksAndMessages(null);
        detach();
        if(display!=null)display.release();
        if(projection!=null)projection.stop();
        if(panel!=null&&panel.isAttachedToWindow())wm.removeView(panel);
        if(bubble!=null&&bubble.isAttachedToWindow())wm.removeView(bubble);
        if(ocr!=null)ocr.close();
        if(translator!=null)translator.close();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
