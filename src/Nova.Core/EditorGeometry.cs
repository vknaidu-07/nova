namespace Nova.Core;

public sealed record EditorGuide(bool Vertical,float Position);
public sealed record EditorPlacement(float X,float Y,IReadOnlyList<EditorGuide> Guides);
public static class EditorGeometry
{
    public static EditorPlacement Place(Control control,float x,float y,IReadOnlyList<Control> controls,int columns=40,int rows=20,bool guides=true,float toleranceX=.01f,float toleranceY=.01f)
    {
        if(!float.IsFinite(x)||!float.IsFinite(y)||!float.IsFinite(toleranceX)||!float.IsFinite(toleranceY)||toleranceX is <0 or >.1f||toleranceY is <0 or >.1f||columns<0||rows<0)throw new ArgumentException("Invalid editor coordinates");
        (float Position,float? Guide) Axis(float raw,float size,int steps,IEnumerable<float> targets,float tolerance)
        {
            var bounded=Math.Clamp(raw,0,1-size);
            var align=guides ? targets.SelectMany(target=>new[]{0f,size/2,size}.Select(offset=>(Position:target-offset,Guide:target,Distance:MathF.Abs(target-offset-bounded))))
                .Where(p=>p.Position>=0 && p.Position+size<=1.0001f && p.Distance<=tolerance).OrderBy(p=>p.Distance).Cast<(float Position,float Guide,float Distance)?>().FirstOrDefault() : null;
            if(align is {} a)return (Math.Clamp(a.Position,0,1-size),a.Guide);
            return (Math.Clamp(steps>0 ? MathF.Round(bounded*steps)/steps : bounded,0,1-size),null);
        }
        var others=controls.Where(c=>c.Id!=control.Id).ToArray();
        var horizontal=Axis(x,control.W,columns,new[]{0f,.5f,1f}.Concat(others.SelectMany(c=>new[]{c.X,c.X+c.W/2,c.X+c.W})),toleranceX);
        var vertical=Axis(y,control.H,rows,new[]{0f,.5f,1f}.Concat(others.SelectMany(c=>new[]{c.Y,c.Y+c.H/2,c.Y+c.H})),toleranceY);
        List<EditorGuide> lines=[];if(horizontal.Guide is float gx)lines.Add(new(true,gx));if(vertical.Guide is float gy)lines.Add(new(false,gy));
        return new(horizontal.Position,vertical.Position,lines);
    }
    public static Control Align(Control control,int? horizontal=null,int? vertical=null)
    {
        if(horizontal is < -1 or >1 || vertical is < -1 or >1)throw new ArgumentOutOfRangeException(nameof(horizontal));
        float Position(int direction,float size)=>direction switch{-1=>0,0=>(1-size)/2,_=>1-size};
        return control with{X=horizontal is int h ? Position(h,control.W) : control.X,Y=vertical is int v ? Position(v,control.H) : control.Y};
    }
}
