using System.Diagnostics;
using System.Drawing.Text;
using System.Runtime.InteropServices;

namespace Nova.Desktop;

internal static class NovaMotion
{
    // CSS ease-out cubic-bezier(0.23, 1, 0.32, 1), shared by the supplied motion guidance.
    internal static float EaseOut(float time) {
        if(time<=0)return 0;if(time>=1)return 1;
        double low=0,high=1;
        for(var i=0;i<16;i++){var u=(low+high)/2;var x=3*(1-u)*(1-u)*u*.23+3*(1-u)*u*u*.32+u*u*u;if(x<time)low=u;else high=u;}
        var t=(low+high)/2;return (float)(3*(1-t)*(1-t)*t+3*(1-t)*t*t+t*t*t);
    }
    internal static bool Allowed=>!SystemInformation.HighContrast && SystemParametersInfo(0x1042,0,out var enabled,0) && enabled;
    [DllImport("user32.dll",SetLastError=true)] [return:MarshalAs(UnmanagedType.Bool)]
    private static extern bool SystemParametersInfo(uint action,uint parameter,[MarshalAs(UnmanagedType.Bool)]out bool value,uint flags);
}

// Onboarding-only text reveal. The control's bounds and all click targets stay fixed.
internal sealed class WelcomeHeading: Control
{
    private readonly System.Windows.Forms.Timer frames=new(){Interval=16};
    private readonly Stopwatch clock=new();
    private bool started,finished;
    private const int WordDuration=160,Stagger=30,TotalDuration=280;
    internal WelcomeHeading(){
        Text="Your phone.\nYour play space.";AccessibleName="Your phone. Your play space.";AccessibleRole=AccessibleRole.StaticText;
        Font=NovaDesign.HeadingFont(48,true);ForeColor=NovaDesign.Text;BackColor=NovaDesign.Background;Size=new Size(440,136);Margin=new Padding(0,0,0,16);
        SetStyle(ControlStyles.UserPaint|ControlStyles.AllPaintingInWmPaint|ControlStyles.OptimizedDoubleBuffer|ControlStyles.ResizeRedraw,true);
        frames.Tick+=(_,_)=>{if(!Visible || !NovaMotion.Allowed || clock.ElapsedMilliseconds>=TotalDuration){finished=true;frames.Stop();}Invalidate();};
    }
    protected override void OnVisibleChanged(EventArgs e){if(started && !Visible){finished=true;frames.Stop();}base.OnVisibleChanged(e);}
    protected override void OnPaint(PaintEventArgs e){
        e.Graphics.Clear(BackColor);e.Graphics.TextRenderingHint=TextRenderingHint.AntiAliasGridFit;
        if(!started){started=true;if(NovaMotion.Allowed){clock.Start();frames.Start();}else finished=true;}
        using var format=(StringFormat)StringFormat.GenericTypographic.Clone();format.FormatFlags|=StringFormatFlags.MeasureTrailingSpaces;
        var wordIndex=0;var lineY=0f;
        foreach(var line in Text.Split('\n')){
            var x=0f;
            foreach(var word in line.Split(' ')){
                var progress=finished?1:NovaMotion.EaseOut(Math.Clamp((clock.ElapsedMilliseconds-wordIndex*Stagger)/(float)WordDuration,0,1));
                var color=word=="space."?Color.FromArgb(238,161,172):ForeColor;
                using var brush=new SolidBrush(Color.FromArgb((int)(255*progress),color));
                e.Graphics.DrawString(word+" ",Font,brush,x,lineY+(finished?0:8*(1-progress)),format);
                x+=e.Graphics.MeasureString(word+" ",Font,int.MaxValue,format).Width;wordIndex++;
            }
            lineY+=Font.GetHeight(e.Graphics)*1.12f;
        }
    }
    protected override void Dispose(bool disposing){if(disposing)frames.Dispose();base.Dispose(disposing);}
}
