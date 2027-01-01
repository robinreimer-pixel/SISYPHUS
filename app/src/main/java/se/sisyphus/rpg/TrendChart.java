package se.sisyphus.rpg;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.DoubleFunction;

final class TrendChart extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int ink=0xffaebbbc,grid=0xff3d494b,accent;
    private final List<PerformanceTrends.Sample> data;
    private final LocalDate first,last;
    private final boolean bars,zero;
    private final DoubleFunction<String> format;
    java.util.function.Consumer<PerformanceTrends.Sample> onSample;
    float downX,downY;
    TrendChart(Context c,List<PerformanceTrends.Sample> points,LocalDate first,LocalDate last,boolean bars,boolean zero,int color,DoubleFunction<String> format){
        super(c);this.data=new ArrayList<>(points);this.first=first;this.last=last;this.bars=bars;this.zero=zero;this.accent=color;this.format=format;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        StringBuilder desc=new StringBuilder();for(var s:points){if(desc.length()>0)desc.append("; ");desc.append(s.day()).append(": ").append(format.apply(s.value()));}setContentDescription(desc.length()==0?"Inga data":desc.toString());
    }
    float dp(float v){return v*getResources().getDisplayMetrics().density;}
    void color(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
    @Override public boolean onTouchEvent(android.view.MotionEvent e){if(onSample==null||data.isEmpty())return false;switch(e.getActionMasked()){case android.view.MotionEvent.ACTION_DOWN:downX=e.getX();downY=e.getY();return true;case android.view.MotionEvent.ACTION_UP:if(Math.abs(e.getX()-downX)<dp(12)&&Math.abs(e.getY()-downY)<dp(12)){float left=dp(49),right=getWidth()-dp(8),plot=right-left;if(plot>0){PerformanceTrends.Sample best=null;float dist=Float.MAX_VALUE;long span=Math.max(1,ChronoUnit.DAYS.between(first,last));for(int i=0;i<data.size();i++){var s=data.get(i);float x=bars?left+plot/data.size()*(i+.5f):left+plot*(float)ChronoUnit.DAYS.between(first,s.day())/span;float d=Math.abs(x-e.getX());if(d<dist){dist=d;best=s;}}if(best!=null){performClick();onSample.accept(best);}}}return true;case android.view.MotionEvent.ACTION_CANCEL:return true;default:return true;}}
    @Override public boolean performClick(){super.performClick();return true;}
    @Override protected void onDraw(Canvas c){super.onDraw(c);
        float w=getWidth(),h=getHeight(),left=dp(49),right=w-dp(8),top=dp(13),bottom=h-dp(25);
        if(right<=left||bottom<=top)return;
        p.setTextSize(dp(10));p.setTypeface(Typeface.DEFAULT);
        if(data.isEmpty()){color(ink);c.drawText("Inga jämförbara data",dp(8),h/2,p);return;}
        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for(var s:data)if(Double.isFinite(s.value())){min=Math.min(min,s.value());max=Math.max(max,s.value());}
        if(!Double.isFinite(min))return;
        if(zero)min=0;else{double pad=Math.max((max-min)*.12,Math.max(Math.abs(max)*.025,.05));min=Math.max(0,min-pad);max+=pad;}
        if(max<=min)max=min+1;
        if(zero)max*=1.08;
        for(int i=0;i<3;i++){float y=bottom-(bottom-top)*i/2f;double val=min+(max-min)*i/2;
            color(grid);p.setStrokeWidth(dp(1));c.drawLine(left,y,right,y,p);color(ink);p.setTextAlign(Paint.Align.RIGHT);c.drawText(format.apply(val),left-dp(5),y+dp(3),p);}
        long span=Math.max(1,ChronoUnit.DAYS.between(first,last));
        float plot=right-left;float slot=plot/Math.max(1,data.size());float prevX=0,prevY=0;boolean prev=false;
        for(int i=0;i<data.size();i++){var s=data.get(i);if(!Double.isFinite(s.value())){prev=false;continue;}
            float x=bars?left+slot*(i+.5f):left+plot*(float)ChronoUnit.DAYS.between(first,s.day())/span;
            float y=bottom-(float)((s.value()-min)/(max-min))*(bottom-top);
            color(accent);
            if(bars){float bw=Math.min(dp(20),slot*.66f);if(s.value()>0)c.drawRoundRect(x-bw/2,y,x+bw/2,bottom,dp(2),dp(2),p);else{color(grid);c.drawCircle(x,bottom,dp(2),p);}}
            else{if(prev){p.setStrokeWidth(dp(1.7f));c.drawLine(prevX,prevY,x,y,p);}c.drawCircle(x,y,dp(3),p);prevX=x;prevY=y;prev=true;}
        }
        color(ink);p.setTextAlign(Paint.Align.LEFT);c.drawText(first.getDayOfMonth()+"/"+first.getMonthValue(),left,bottom+dp(17),p);
        p.setTextAlign(Paint.Align.RIGHT);c.drawText(last.getDayOfMonth()+"/"+last.getMonthValue(),right,bottom+dp(17),p);p.setTextAlign(Paint.Align.LEFT);
    }
}
