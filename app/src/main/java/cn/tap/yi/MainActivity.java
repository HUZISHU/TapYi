package cn.tap.yi;

import android.app.Activity;
import android.content.*;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import com.google.mlkit.nl.translate.Translator;
import static cn.tap.yi.Ui.*;

public class MainActivity extends Activity {
    private TextView action,status;
    private boolean ready,loading;
    private Translator translator;
    private final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){
        public void run(){render();handler.postDelayed(this,800);}
    };
    public void onCreate(Bundle state){
        super.onCreate(state);
        Ui u=new Ui(this);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(0xfff4f7f4);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout page=u.box(22,0xfff4f7f4);
        scroll.addView(page); setContentView(scroll);
        u.label(page,"点译     /     屏幕翻译",16,GREEN);
        u.label(page,"英语  →  简体中文",29,INK).setPadding(0,u.dp(22),0,u.dp(24));
        LinearLayout card=u.box(18,WHITE); page.addView(card,-1,-2);
        status=u.label(card,"",15,INK);
        action=u.button(card,"",true,v->advance());
        u.label(page,"使用方法",20,INK).setPadding(0,u.dp(24),0,u.dp(6));
        u.label(page,"①  首次联网下载翻译模型，建议用 Wi-Fi。\n②  允许悬浮窗，返回后开启屏幕共享。跨应用时请选择整个屏幕。\n③  打开英文页面，轻点「译」。拖动可换位置，长按可停止。",15,GRAY);
        u.label(page,"试一试",17,GREEN).setPadding(0,u.dp(22),0,0);
        u.label(page,"Welcome! Tap here to get started.",17,INK);
        u.label(page,"共享期间，仅在点按时读取一帧。截图不保存，文字识别与翻译在手机上完成。请避开敏感页面。",13,GRAY);
        translator=translator();
    }
    private void render(){
        boolean active=ScreenService.active;
        action.setEnabled(active||!loading);
        action.setAlpha(action.isEnabled()?1f:0.55f);
        action.setText(active?"停止屏幕翻译":loading?"正在准备…":!ready?"准备翻译模型":!Settings.canDrawOverlays(this)?"允许显示悬浮球":"开启屏幕翻译");
        if(active) status.setText("屏幕共享中 · 点按悬浮球翻译当前页面");
        else if(ready)status.setText("模型已就绪 · 可离线翻译");
        else if(!loading && !status.getText().toString().contains("失败")) status.setText("首次使用，请先准备本地翻译模型。");
    }
    private void advance(){
        if(ScreenService.active){stopService(new Intent(this,ScreenService.class));return;}
        if(!ready){
            loading=true;status.setText("正在检查或下载模型，请保持联网…");render();
            translator.downloadModelIfNeeded().addOnCompleteListener(t->{
                if(isDestroyed())return;
                loading=false;ready=t.isSuccessful();
                if(!ready)status.setText("模型准备失败。请确认网络可连接 Google 模型下载服务后重试。");
                render();
            });return;
        }
        if(!Settings.canDrawOverlays(this)){
            try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
            catch(ActivityNotFoundException e){Toast.makeText(this,"请在系统设置里允许点译显示悬浮窗",Toast.LENGTH_LONG).show();}
            return;
        }
        startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),33);
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==33 && result==RESULT_OK && data!=null){
            startForegroundService(new Intent(this,ScreenService.class).putExtra("grant",data));
        }
    }
    protected void onResume(){super.onResume();refresh.run();}
    protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
    protected void onDestroy(){translator.close();super.onDestroy();}
}
