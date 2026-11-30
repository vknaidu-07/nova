using System.Drawing.Drawing2D;
using System.Drawing.Text;
using System.Runtime.InteropServices;

namespace Nova.Desktop;

internal static class NovaDesign
{
    internal static readonly Color Background=Color.FromArgb(11,11,12), Surface=Color.FromArgb(20,20,22), Raised=Color.FromArgb(28,28,31), Border=Color.FromArgb(42,42,46), Text=Color.FromArgb(236,236,238), Muted=Color.FromArgb(160,160,168), Disabled=Color.FromArgb(107,107,115), Accent=Color.FromArgb(215,38,61), AccentHover=Color.FromArgb(230,57,80), AccentActive=Color.FromArgb(176,30,49), AccentSoft=Color.FromArgb(31,215,38,61), Danger=Color.FromArgb(224,90,103);
    internal static readonly Color Connected = Color.FromArgb(61, 220, 151), Waiting = Color.FromArgb(245, 185, 74);
    private static readonly PrivateFontCollection Fonts=new();
    private static FontFamily Family=FontFamily.GenericSansSerif;
    private static FontFamily HeadingFamily=FontFamily.GenericSansSerif;
    private static FontFamily StrongFamily=FontFamily.GenericSansSerif;
    private static FontFamily StrongHeadingFamily=FontFamily.GenericSansSerif;
    internal static readonly Color ActionFill=Color.FromArgb(194,34,56), ActionHover=Color.FromArgb(203,38,60), Selection=Color.FromArgb(48,25,32), Outline=Color.FromArgb(112,114,123);
    internal static void LoadFonts() {
        foreach(var file in new[]{"Inter-Regular.ttf","Inter-Medium.ttf","Inter-SemiBold.ttf","Manrope-Medium.ttf","Manrope-SemiBold.ttf","Manrope-Bold.ttf"}) {
            var path=Path.Combine(AppContext.BaseDirectory,"assets","fonts",file);
            if(File.Exists(path)) { AddFontResourceEx(path,0x10,IntPtr.Zero); Fonts.AddFontFile(path); }
        }
        Family=Fonts.Families.FirstOrDefault(x=>x.Name=="Inter") ?? Fonts.Families.FirstOrDefault() ?? new FontFamily("Segoe UI");
        StrongFamily=Fonts.Families.FirstOrDefault(x=>x.Name=="Inter SemiBold") ?? Family;
        HeadingFamily=Fonts.Families.FirstOrDefault(x=>x.Name=="Manrope Medium") ?? Fonts.Families.FirstOrDefault(x=>x.Name=="Manrope") ?? Family;
        StrongHeadingFamily=Fonts.Families.FirstOrDefault(x=>x.Name=="Manrope SemiBold") ?? HeadingFamily;
    }
    internal static Font Font(float pixels=14,bool strong=false)=>new(strong?StrongFamily:Family,pixels,FontStyle.Regular,GraphicsUnit.Pixel);
    internal static Font HeadingFont(float pixels=14,bool strong=false)=>new(strong?StrongHeadingFamily:HeadingFamily,pixels,FontStyle.Regular,GraphicsUnit.Pixel);
    internal static Label Label(string text,int size=14,bool strong=false,Color? color=null)=>new(){Text=text,AutoSize=true,Font=strong?HeadingFont(size,true):Font(size),ForeColor=color??Text,BackColor=Color.Transparent,Margin=new Padding(0,0,0,12)};
    internal static NovaButton Button(string text,Action action,bool primary=false) {var b=new NovaButton {Text=text,Primary=primary,AutoSize=true,MinimumSize=new Size(112,44)};b.Click+=(_,_)=>action();return b;}
    internal static GraphicsPath Rounded(RectangleF r,float radius=12) {
        var p=new GraphicsPath();if(r.Width<=0 || r.Height<=0)return p;
        var d=Math.Min(radius*2,Math.Min(r.Width,r.Height));
        p.AddArc(r.X,r.Y,d,d,180,90);p.AddArc(r.Right-d,r.Y,d,d,270,90);p.AddArc(r.Right-d,r.Bottom-d,d,d,0,90);p.AddArc(r.X,r.Bottom-d,d,d,90,90);p.CloseFigure();return p;
    }
    internal static void Apply(Control c) {
        c.Font=Font();c.ForeColor=Text;
        if(c is TextBox or ListBox or ComboBox or NumericUpDown) { c.BackColor=Raised; c.ForeColor=Text; }
        else if(c is Button b) {b.FlatStyle=FlatStyle.Flat;b.FlatAppearance.BorderColor=Border;b.FlatAppearance.MouseOverBackColor=AccentSoft;b.FlatAppearance.MouseDownBackColor=AccentActive;b.BackColor=Raised;b.UseVisualStyleBackColor=false;b.MinimumSize=new Size(0,36);}
        else if(c is not NovaButton)c.BackColor=c is SurfacePanel ? Surface : Background;
        if(c is ListBox listBox)listBox.BorderStyle=BorderStyle.None;
        if(c is TextBox textBox)textBox.BorderStyle=BorderStyle.FixedSingle;
        if(c is NumericUpDown number)number.BorderStyle=BorderStyle.FixedSingle;
        if(c is ComboBox combo) StyleCombo(combo);
        if(c is CheckBox check) { check.BackColor=Color.Transparent; check.ForeColor=Text; }
        if(c is Label l) {l.AutoEllipsis=true;}
        foreach(Control child in c.Controls)Apply(child);
    }
    internal static void StyleCombo(ComboBox combo) {
        combo.FlatStyle=FlatStyle.Flat;combo.DrawMode=DrawMode.OwnerDrawFixed;combo.BackColor=Raised;combo.ForeColor=Text;
        combo.DrawItem+=(_,e)=>{
            using var fill=new SolidBrush((e.State&DrawItemState.Selected)!=0?Selection:Raised);e.Graphics.FillRectangle(fill,e.Bounds);
            var label=e.Index>=0&&e.Index<combo.Items.Count?combo.GetItemText(combo.Items[e.Index]):combo.Text;
            TextRenderer.DrawText(e.Graphics,label,combo.Font,e.Bounds,Text,TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis);
            if((e.State&DrawItemState.Focus)!=0)e.DrawFocusRectangle();
        };
    }
    [DllImport("gdi32.dll",CharSet=CharSet.Unicode)] private static extern int AddFontResourceEx(string file,uint flags,IntPtr reserved);
}
// A single owner-painted control avoids native BUTTON nonclient/theme painting at
// rounded corners. It retains Click, tab focus, Space/Enter and IButtonControl.
internal sealed class NovaButton: Control, IButtonControl
{
    internal bool Primary,Selected,Danger,Ghost,Leading;
    internal Action<Graphics, Pen>? DrawIcon;
    private bool hovered,pressed,keyboardPressed,isDefault;
    [System.ComponentModel.DesignerSerializationVisibility(System.ComponentModel.DesignerSerializationVisibility.Hidden)]
    public DialogResult DialogResult {get;set;}
    internal NovaButton() {
        SetStyle(ControlStyles.UserPaint|ControlStyles.AllPaintingInWmPaint|ControlStyles.OptimizedDoubleBuffer|ControlStyles.ResizeRedraw|ControlStyles.Opaque|ControlStyles.Selectable|ControlStyles.StandardClick,true);
        SetStyle(ControlStyles.StandardDoubleClick,false);
        BackColor=NovaDesign.Background;ForeColor=NovaDesign.Text;Font=NovaDesign.Font(14,true);
        Cursor=Cursors.Hand;Padding=new Padding(12,8,12,8);TabStop=true;AccessibleRole=AccessibleRole.PushButton;
    }
    public override Size GetPreferredSize(Size proposedSize) {
        var text=TextRenderer.MeasureText(Text,Font,Size.Empty,TextFormatFlags.SingleLine|TextFormatFlags.NoPadding);
        return new Size(Math.Max(MinimumSize.Width,text.Width+Padding.Horizontal+12),Math.Max(MinimumSize.Height,text.Height+Padding.Vertical+8));
    }
    public void NotifyDefault(bool value){isDefault=value;Invalidate();}
    public void PerformClick(){if(CanSelect && Enabled)OnClick(EventArgs.Empty);}
    protected override bool ProcessDialogKey(Keys keyData){if(keyData==Keys.Enter && Focused){PerformClick();return true;}return base.ProcessDialogKey(keyData);}
    protected override bool IsInputKey(Keys keyData)=>keyData==Keys.Space || base.IsInputKey(keyData);
    protected override void OnKeyDown(KeyEventArgs e){if(e.KeyCode==Keys.Space && e.Modifiers==Keys.None && Enabled){keyboardPressed=true;pressed=true;e.Handled=true;e.SuppressKeyPress=true;Invalidate();}base.OnKeyDown(e);}
    protected override void OnKeyUp(KeyEventArgs e){if(e.KeyCode==Keys.Space && keyboardPressed){keyboardPressed=false;pressed=false;e.Handled=true;Invalidate();PerformClick();}base.OnKeyUp(e);}
    protected override void OnGotFocus(EventArgs e){Invalidate();base.OnGotFocus(e);}
    protected override void OnLostFocus(EventArgs e){keyboardPressed=pressed=false;Invalidate();base.OnLostFocus(e);}
    protected override void OnMouseEnter(EventArgs e){hovered=true;Invalidate();base.OnMouseEnter(e);}
    protected override void OnMouseLeave(EventArgs e){hovered=false;Invalidate();base.OnMouseLeave(e);}
    protected override void OnMouseDown(MouseEventArgs e){if(e.Button==MouseButtons.Left){Focus();pressed=true;Invalidate();}base.OnMouseDown(e);}
    protected override void OnMouseUp(MouseEventArgs e){pressed=false;Invalidate();base.OnMouseUp(e);}
    protected override void OnMouseCaptureChanged(EventArgs e){if(!Capture){pressed=false;Invalidate();}base.OnMouseCaptureChanged(e);}
    protected override void OnEnabledChanged(EventArgs e){if(!Enabled)hovered=pressed=keyboardPressed=false;Cursor=Enabled?Cursors.Hand:Cursors.No;Invalidate();base.OnEnabledChanged(e);}
    protected override void OnPaintBackground(PaintEventArgs e) { }
    protected override void OnPaint(PaintEventArgs e) {
        e.Graphics.Clear(Parent?.BackColor??NovaDesign.Background);
        if(Width<5 || Height<5)return;
        e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;e.Graphics.PixelOffsetMode=PixelOffsetMode.HighQuality;
        var fill=!Enabled?NovaDesign.Surface:Primary?(pressed?NovaDesign.AccentActive:hovered?NovaDesign.ActionHover:NovaDesign.ActionFill):Selected?NovaDesign.Selection:hovered?NovaDesign.Raised:Ghost?Parent?.BackColor??BackColor:BackColor;
        using var path=NovaDesign.Rounded(new RectangleF(2,2,Width-5,Height-5),8);
        using var brush=new SolidBrush(fill);e.Graphics.FillPath(brush,path);
        if(!Primary && !Ghost){using var border=new Pen(hovered?NovaDesign.Outline:NovaDesign.Border);e.Graphics.DrawPath(border,path);}
        if(Focused||isDefault){using var ring=NovaDesign.Rounded(new RectangleF(1,1,Width-3,Height-3),9);using var pen=new Pen(NovaDesign.Accent,2);e.Graphics.DrawPath(pen,ring);}
        var color=!Enabled?NovaDesign.Disabled:Danger?NovaDesign.Danger:Selected?NovaDesign.AccentHover:NovaDesign.Text;
        if (Leading && Selected)
        {
            using var indicator = new SolidBrush(NovaDesign.Accent);
            e.Graphics.FillRectangle(indicator, 2, 12, 3, Math.Max(0, Height - 24));
        }
        var textBounds = Leading ? Rectangle.Inflate(ClientRectangle, -14, 0) : ClientRectangle;
        if (DrawIcon != null)
        {
            var saved = e.Graphics.Save();
            e.Graphics.TranslateTransform(14, (Height - 16) / 2f);
            using var iconPen = new Pen(color, 1.4f);
            DrawIcon(e.Graphics, iconPen);
            e.Graphics.Restore(saved);
            textBounds.X += 24;
            textBounds.Width -= 24;
        }
        var alignment = Leading ? TextFormatFlags.Left : TextFormatFlags.HorizontalCenter;
        TextRenderer.DrawText(e.Graphics,Text,Font,textBounds,color,alignment|TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis|TextFormatFlags.SingleLine|TextFormatFlags.PreserveGraphicsClipping);
    }
    protected override AccessibleObject CreateAccessibilityInstance()=>new ButtonAccessibility(this);
    private sealed class ButtonAccessibility(NovaButton owner):ControlAccessibleObject(owner) {
        public override AccessibleRole Role=>AccessibleRole.PushButton;
        public override string DefaultAction=>"Press";
        public override void DoDefaultAction()=>owner.PerformClick();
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
        base.OnPaint(e);var g=e.Graphics;g.SmoothingMode=SmoothingMode.AntiAlias;
        if(Width<80 || Height<100)return;
        var saved=g.Save();var scale=Math.Min((Width-48)/600f,(Height-88)/400f);
        g.TranslateTransform(Width/2f,Height/2f-12);g.RotateTransform(-8);g.ScaleTransform(scale,scale);g.TranslateTransform(-300,-190);
        using var body=new GraphicsPath();
        body.AddBezier(160,65,210,30,390,30,440,65);body.AddBezier(440,65,500,55,540,110,548,155);
        body.AddLine(548,155,580,300);body.AddBezier(580,300,592,360,532,382,500,342);
        body.AddLine(500,342,432,258);body.AddBezier(432,258,390,276,210,276,168,258);
        body.AddLine(168,258,100,342);body.AddBezier(100,342,68,382,8,360,20,300);
        body.AddLine(20,300,52,155);body.AddBezier(52,155,60,110,100,55,160,65);body.CloseFigure();
        using var shadow=new SolidBrush(Color.FromArgb(42,0,0,0));g.TranslateTransform(0,18);g.FillPath(shadow,body);g.TranslateTransform(0,-10);
        using var under=new SolidBrush(Color.FromArgb(22,22,27));g.FillPath(under,body);g.TranslateTransform(0,-8);
        using var shell=new SolidBrush(Color.FromArgb(40,40,47));using var edge=new Pen(Color.FromArgb(79,79,89),1.5f);g.FillPath(shell,body);g.DrawPath(edge,body);
        using var inset=new SolidBrush(Color.FromArgb(18,18,23));using var trim=new Pen(Color.FromArgb(69,69,79),1.4f);
        using(var pad=NovaDesign.Rounded(new RectangleF(222,88,156,76),10)){g.FillPath(inset,pad);g.DrawPath(trim,pad);}
        using(var bar=new SolidBrush(NovaDesign.ActionFill))g.FillRectangle(bar,228,83,144,3);
        using var shoulder=new SolidBrush(Color.FromArgb(31,31,37));
        using(var left=NovaDesign.Rounded(new RectangleF(83,55,82,18),6))g.FillPath(shoulder,left);
        using(var right=NovaDesign.Rounded(new RectangleF(435,55,82,18),6))g.FillPath(shoulder,right);
        foreach(var x in new[]{225,375}){
            g.FillEllipse(inset,x-49,185,98,98);g.DrawEllipse(trim,x-49,185,98,98);
            using var cap=new SolidBrush(Color.FromArgb(57,57,65));g.FillEllipse(cap,x-34,193,68,68);
            using var rim=new Pen(Color.FromArgb(101,101,111),1.2f);g.DrawArc(rim,x-34,193,68,68,200,140);
            using var inner=new Pen(Color.FromArgb(70,70,80));g.DrawEllipse(inner,x-26,201,52,52);
        }
        foreach(var r in new[]{new RectangleF(132,112,24,35),new RectangleF(132,161,24,35),new RectangleF(101,142,35,24),new RectangleF(152,142,35,24)}){
            using var shape=NovaDesign.Rounded(r,4);g.FillPath(inset,shape);g.DrawPath(trim,shape);
        }
        using var glyph=new Pen(Color.FromArgb(202,202,211),2.4f);
        foreach(var center in new[]{new PointF(458,116),new PointF(496,154),new PointF(458,192),new PointF(420,154)}){g.FillEllipse(inset,center.X-17,center.Y-17,34,34);g.DrawEllipse(trim,center.X-17,center.Y-17,34,34);}
        g.DrawPolygon(glyph,[new PointF(458,108),new PointF(466,122),new PointF(450,122)]);
        g.DrawEllipse(glyph,489,147,14,14);g.DrawRectangle(glyph,413,147,14,14);g.DrawLine(glyph,452,186,464,198);g.DrawLine(glyph,464,186,452,198);
        using var small=new SolidBrush(NovaDesign.ActionFill);g.FillEllipse(small,292,243,16,16);
        g.FillEllipse(inset,187,112,15,10);g.FillEllipse(inset,398,112,15,10);
        g.Restore(saved);
        using var captionFont=NovaDesign.Font(12);using var caption=new SolidBrush(NovaDesign.Muted);
        using var format=new StringFormat{Alignment=StringAlignment.Center};
        g.DrawString($"{profile.Layers[0].Controls.Count} touch controls · Your layout, your way",captionFont,caption,new RectangleF(16,Height-40,Width-32,32),format);
    }
}

// Keep the disabled input switch legible on dark surfaces without changing its state rules.
internal sealed class NovaCheckBox: CheckBox
{
    internal readonly bool Switch;
    internal NovaCheckBox(bool asSwitch = false){Switch = asSwitch;SetStyle(ControlStyles.UserPaint|ControlStyles.AllPaintingInWmPaint|ControlStyles.OptimizedDoubleBuffer,true);}
    protected override void OnPaint(PaintEventArgs e){
        e.Graphics.Clear(Parent?.BackColor??NovaDesign.Surface);
        e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
        var box = new RectangleF(1, (Height - 18) / 2f, Switch ? 34 : 16, 18);
        using var path = NovaDesign.Rounded(box, Switch ? 9 : 3);
        using var fill = new SolidBrush(Checked ? NovaDesign.ActionFill : NovaDesign.Raised);
        using var edge = new Pen(Enabled ? NovaDesign.Outline : NovaDesign.Border);
        e.Graphics.FillPath(fill, path);
        e.Graphics.DrawPath(edge, path);
        if (Switch)
        {
            using var knob = new SolidBrush(Enabled ? NovaDesign.Text : NovaDesign.Muted);
            e.Graphics.FillEllipse(knob, Checked ? 19 : 4, box.Y + 3, 12, 12);
        }
        else if (Checked)
        {
            using var tick = new Pen(NovaDesign.Text, 2);
            e.Graphics.DrawLines(tick, [new PointF(4, box.Y + 9), new PointF(7, box.Y + 12), new PointF(13, box.Y + 5)]);
        }
        var inset = Switch ? 43 : 25;
        TextRenderer.DrawText(e.Graphics,Text,Font,new Rectangle(inset,0,Math.Max(0,Width-inset),Height),Enabled?NovaDesign.Text:NovaDesign.Muted,TextFormatFlags.VerticalCenter|TextFormatFlags.WordBreak);
        if(Focused)ControlPaint.DrawFocusRectangle(e.Graphics,ClientRectangle,NovaDesign.Accent,Parent?.BackColor??BackColor);
    }
}
