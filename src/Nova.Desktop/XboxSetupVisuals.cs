using System.Drawing.Drawing2D;

namespace Nova.Desktop;

internal sealed class XboxSetupCard : Panel
{
    internal XboxSetupCard(){DoubleBuffered=true;BackColor=NovaDesign.Surface;}
    protected override void OnPaintBackground(PaintEventArgs e)
    {
        e.Graphics.Clear(Parent?.BackColor??NovaDesign.Background);e.Graphics.SmoothingMode=SmoothingMode.AntiAlias;
        using var path=NovaDesign.Rounded(new RectangleF(.5f,.5f,Width-1,Height-1),14*DeviceDpi/96f);
        using var fill=new SolidBrush(NovaDesign.Surface);using var edge=new Pen(NovaDesign.Border);
        e.Graphics.FillPath(fill,path);e.Graphics.DrawPath(edge,path);
    }
}

internal sealed class XboxSetupStep : Panel
{
    private readonly int number;
    private readonly Label title,description;
    private bool active,complete;
    internal XboxSetupStep(int number,string heading,string help)
    {
        this.number=number;Name="xboxSetupStep"+number;BackColor=NovaDesign.Surface;DoubleBuffered=true;AccessibleRole=AccessibleRole.Grouping;AccessibleName=heading;
        title=NovaDesign.Label(heading,19,true);description=NovaDesign.Label(help,14,false,NovaDesign.Muted);
        title.AutoSize=description.AutoSize=false;Controls.Add(title);Controls.Add(description);
    }
    internal void SetState(bool active,bool complete,string help)
    {
        if(this.active!=active||this.complete!=complete){this.active=active;this.complete=complete;Invalidate();}
        title.ForeColor=active||complete?NovaDesign.Text:NovaDesign.Muted;description.Text=help;AccessibleDescription=help;
    }
    protected override void OnLayout(LayoutEventArgs e)
    {
        base.OnLayout(e);if(title==null)return;
        int Px(int n)=>(int)Math.Round(n*DeviceDpi/96f);
        var action=Controls.OfType<NovaButton>().FirstOrDefault();var space=action!=null?Px(200):0;
        var textWidth=Math.Max(0,Width-Px(56)-space);
        title.SetBounds(Px(56),Px(8),textWidth,Px(26));description.SetBounds(Px(56),Px(36),textWidth,Px(44));
        action?.SetBounds(Width-Px(184),Px(18),Px(184),Px(48));
    }
    protected override void OnPaint(PaintEventArgs e)
    {
        base.OnPaint(e);var g=e.Graphics;g.SmoothingMode=SmoothingMode.AntiAlias;var scale=DeviceDpi/96f;
        var circle=new RectangleF(0,16*scale,36*scale,36*scale);
        using var edge=new Pen(active?NovaDesign.Accent:NovaDesign.Outline,1.5f*scale);
        if(active){using var fill=new SolidBrush(NovaDesign.ActionFill);g.FillEllipse(fill,circle);}
        else g.DrawEllipse(edge,circle);
        if(complete)
        {
            using var check=new Pen(NovaDesign.Text,2*scale);g.DrawLines(check,new PointF[]{new(10*scale,34*scale),new(16*scale,40*scale),new(27*scale,28*scale)});
        }
        else
        {
            using var font=NovaDesign.Font(18*scale,true);TextRenderer.DrawText(g,number.ToString(),font,Rectangle.Round(circle),active?NovaDesign.Text:NovaDesign.Muted,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter);
        }
        if(number<3){using var divider=new Pen(NovaDesign.Border);g.DrawLine(divider,0,Height-1,Width,Height-1);}
    }
}

internal sealed class XboxStatusIcon(bool controller) : Control
{
    protected override void OnPaint(PaintEventArgs e)
    {
        var g=e.Graphics;g.SmoothingMode=SmoothingMode.AntiAlias;var s=Math.Min(Width/44f,Height/52f);g.ScaleTransform(s,s);
        using var pen=new Pen(NovaDesign.Text,1.7f);
        if(controller)
        {
            using var path=NovaDesign.Rounded(new RectangleF(4,14,34,24),8);g.DrawPath(pen,path);
            g.DrawLine(pen,10,26,20,26);g.DrawLine(pen,15,21,15,31);g.DrawEllipse(pen,27,21,2,2);g.DrawEllipse(pen,31,27,2,2);
        }
        else{using var path=NovaDesign.Rounded(new RectangleF(11,7,23,38),4);g.DrawPath(pen,path);g.DrawLine(pen,20,40,25,40);}
    }
}

internal sealed class XboxControllerIllustration : Control
{
    internal XboxControllerIllustration(){DoubleBuffered=true;BackColor=NovaDesign.Surface;Font=NovaDesign.Font(12);AccessibleRole=AccessibleRole.Graphic;AccessibleName="Xbox controller: analog sticks, triggers and A/B/X/Y";}
    protected override void OnPaint(PaintEventArgs e)
    {
        base.OnPaint(e);var g=e.Graphics;g.SmoothingMode=SmoothingMode.AntiAlias;
        using(var divider=new Pen(NovaDesign.Border))g.DrawLine(divider,0,0,0,Height);
        var scale=Math.Min(Width/320f,(Height-42)/230f);var saved=g.Save();g.TranslateTransform((Width-320*scale)/2,12);g.ScaleTransform(scale,scale);
        using var pen=new Pen(NovaDesign.Muted,1.8f);
        using var body=new GraphicsPath();
        body.AddBezier(74,43,103,27,216,27,245,43);body.AddBezier(245,43,268,47,279,74,286,111);
        body.AddLine(286,111,306,194);body.AddBezier(306,194,314,230,291,236,270,214);body.AddLine(270,214,229,177);
        body.AddBezier(229,177,189,185,130,185,92,177);body.AddLine(92,177,50,214);body.AddBezier(50,214,28,236,6,230,14,194);
        body.AddLine(14,194,34,111);body.AddBezier(34,111,41,74,51,47,74,43);body.CloseFigure();g.DrawPath(pen,body);
        g.DrawLines(pen,[new(58,49),new(64,25),new(91,21),new(108,34)]);g.DrawLines(pen,[new(212,34),new(229,21),new(256,25),new(262,49)]);
        foreach(var center in new[]{new PointF(90,91),new PointF(207,148)}){g.DrawEllipse(pen,center.X-23,center.Y-23,46,46);g.DrawEllipse(pen,center.X-15,center.Y-15,30,30);}
        g.DrawPolygon(pen,[new(115,121),new(129,121),new(129,135),new(143,135),new(143,149),new(129,149),new(129,163),new(115,163),new(115,149),new(101,149),new(101,135),new(115,135)]);
        using var font=NovaDesign.Font(14);using var glyph=new SolidBrush(NovaDesign.Muted);using var centered=new StringFormat{Alignment=StringAlignment.Center,LineAlignment=StringAlignment.Center};
        foreach(var (letter,center) in new[]{("Y",new Point(245,62)),("X",new Point(220,87)),("B",new Point(270,87)),("A",new Point(245,112))})
        {g.DrawEllipse(pen,center.X-12,center.Y-12,24,24);g.DrawString(letter,font,glyph,new RectangleF(center.X-12,center.Y-12,24,24),centered);}
        g.DrawEllipse(pen,155,69,10,10);g.Restore(saved);
        TextRenderer.DrawText(g,"Analog sticks · Triggers · A/B/X/Y",Font,new Rectangle(0,Height-34,Width,30),NovaDesign.Muted,TextFormatFlags.HorizontalCenter|TextFormatFlags.VerticalCenter|TextFormatFlags.EndEllipsis);
    }
}
