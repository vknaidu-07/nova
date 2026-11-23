using System.Drawing.Drawing2D;
using System.Drawing.Text;
using System.Runtime.InteropServices;

namespace Nova.Desktop;

internal static class NovaDesign
{
    internal static readonly Color Background=Color.FromArgb(24,24,24), Surface=Color.FromArgb(31,31,31), Raised=Color.FromArgb(39,39,39), Border=Color.FromArgb(119,119,119), Accent=Color.FromArgb(214,186,139), Text=Color.FromArgb(243,241,235), Muted=Color.FromArgb(183,179,169), Danger=Color.FromArgb(242,175,181);
    private static readonly PrivateFontCollection Fonts=new();
    private static FontFamily Family=FontFamily.GenericSansSerif;
    internal static void LoadFonts() {
        foreach(var file in new[]{"Poppins-Regular.ttf","Poppins-SemiBold.ttf"}) {
            var path=Path.Combine(AppContext.BaseDirectory,"assets","fonts",file);
            if(File.Exists(path)) { AddFontResourceEx(path,0x10,IntPtr.Zero); Fonts.AddFontFile(path); }
        }
        Family=Fonts.Families.FirstOrDefault() ?? new FontFamily("Segoe UI");
    }
    internal static Font Font(float pixels=14,bool strong=false)=>new(Family,pixels,strong?FontStyle.Bold:FontStyle.Regular,GraphicsUnit.Pixel);
    internal static Label Label(string text,int size=14,bool strong=false,Color? color=null)=>new(){Text=text,AutoSize=true,Font=Font(size,strong),ForeColor=color??Text,BackColor=Color.Transparent,Margin=new Padding(0,0,0,12)};
    internal static NovaButton Button(string text,Action action,bool primary=false) {var b=new NovaButton {Text=text,Primary=primary,AutoSize=true,MinimumSize=new Size(112,44)};b.Click+=(_,_)=>action();return b;}
    internal static GraphicsPath Rounded(RectangleF r,float radius=12) {
        var p=new GraphicsPath();var d=Math.Min(radius*2,Math.Min(r.Width,r.Height));
        p.AddArc(r.X,r.Y,d,d,180,90);p.AddArc(r.Right-d,r.Y,d,d,270,90);p.AddArc(r.Right-d,r.Bottom-d,d,d,0,90);p.AddArc(r.X,r.Bottom-d,d,d,90,90);p.CloseFigure();return p;
    }
    internal static void Apply(Control c) {
        c.Font=Font();c.ForeColor=Text;
        if(c is TextBox or ListBox or ComboBox or NumericUpDown)c.BackColor=Raised;
        else if(c is Button b && c is not NovaButton) {b.FlatStyle=FlatStyle.Flat;b.FlatAppearance.BorderColor=Border;b.BackColor=Raised;b.UseVisualStyleBackColor=false;b.MinimumSize=new Size(0,36);}
        else if(c is not NovaButton)c.BackColor=c is SurfacePanel ? Surface : Background;
        if(c is ComboBox combo) StyleCombo(combo);
        if(c is Label l) {l.AutoEllipsis=true;}
        foreach(Control child in c.Controls)Apply(child);
    }
    internal static void StyleCombo(ComboBox combo) {
        combo.FlatStyle=FlatStyle.Flat;combo.DrawMode=DrawMode.OwnerDrawFixed;combo.BackColor=Raised;combo.ForeColor=Text;
        combo.DrawItem+=(_,e)=>{
            using var fill=new SolidBrush((e.State&DrawItemState.Selected)!=0?Surface:Raised);e.Graphics.FillRectangle(fill,e.Bounds);
            var label=e.Index>=0&&e.Index<combo.Items.Count?combo.GetItemText(combo.Items[e.Index]):combo.Text;
            TextRenderer.DrawText(e.Graphics,label,combo.Font,e.Bounds,Text,TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis);
            if((e.State&DrawItemState.Focus)!=0)e.DrawFocusRectangle();
        };
    }
    [DllImport("gdi32.dll",CharSet=CharSet.Unicode)] private static extern int AddFontResourceEx(string file,uint flags,IntPtr reserved);
}
internal sealed class NovaButton: Button
{
    internal bool Primary,Selected,Danger;
    private bool hovered;
    internal NovaButton() {BackColor=NovaDesign.Background;FlatStyle=FlatStyle.Flat;FlatAppearance.BorderSize=0;Font=NovaDesign.Font(14,true);Cursor=Cursors.Hand;Padding=new Padding(12,8,12,8);SetStyle(ControlStyles.UserPaint|ControlStyles.OptimizedDoubleBuffer|ControlStyles.ResizeRedraw,true);}
    protected override void OnMouseEnter(EventArgs e){hovered=true;Invalidate();base.OnMouseEnter(e);}
    protected override void OnMouseLeave(EventArgs e){hovered=false;Invalidate();base.OnMouseLeave(e);}
    protected override void OnPaintBackground(PaintEventArgs e) {e.Graphics.Clear(Parent?.BackColor??NovaDesign.Background);}
    protected override void OnPaint(PaintEventArgs e) {
        e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
        var fill=Primary&&Enabled?NovaDesign.Accent:(hovered||Selected?NovaDesign.Raised:BackColor);
        using var path=NovaDesign.Rounded(new RectangleF(1,1,Width-2,Height-2),8);using var brush=new SolidBrush(fill);e.Graphics.FillPath(brush,path);
        if(!Primary && !Selected){using var border=new Pen(NovaDesign.Border);e.Graphics.DrawPath(border,path);}
        if(Focused){using var pen=new Pen(NovaDesign.Accent,2);e.Graphics.DrawPath(pen,path);}
        var text=!Enabled?NovaDesign.Muted:Danger?NovaDesign.Danger:Primary?NovaDesign.Background:Selected?NovaDesign.Accent:NovaDesign.Text;
        TextRenderer.DrawText(e.Graphics,Text,Font,ClientRectangle,text,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis);
    }
}
internal sealed class SurfacePanel: Panel
{
    internal SurfacePanel() {BackColor=NovaDesign.Surface;Padding=new Padding(24);DoubleBuffered=true;}
}
internal sealed class LayoutPreview: Panel
{
    private readonly Nova.Core.Profile profile;
    internal LayoutPreview(Nova.Core.Profile p) {profile=p;DoubleBuffered=true;SetStyle(ControlStyles.ResizeRedraw,true);BackColor=NovaDesign.Surface;}
    protected override void OnPaint(PaintEventArgs e) {
        base.OnPaint(e);e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
        foreach(var c in profile.Layers[0].Controls) {
            var r=new RectangleF(16+c.X*(Width-32),16+c.Y*(Height-32),c.W*(Width-32),c.H*(Height-32));
            using var fill=new SolidBrush(NovaDesign.Raised);using var pen=new Pen(NovaDesign.Border);
            if(c.Shape=="circle") {var d=Math.Min(r.Width,r.Height);var circle=new RectangleF(r.X+(r.Width-d)/2,r.Y+(r.Height-d)/2,d,d);e.Graphics.FillEllipse(fill,circle);e.Graphics.DrawEllipse(pen,circle);}
            else {using var path=NovaDesign.Rounded(r,4);e.Graphics.FillPath(fill,path);e.Graphics.DrawPath(pen,path);}
        }
    }
}
