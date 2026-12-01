namespace Nova.Desktop;

internal sealed record BindingItem(string Action,string Label,string Group);
internal sealed class BindingPicker : Form
{
    private readonly ListBox choices=new(){Dock=DockStyle.Fill,DisplayMember=nameof(BindingItem.Label),IntegralHeight=false};
    private readonly TextBox search=new(){Dock=DockStyle.Top,PlaceholderText="Find a key…",AccessibleName="Find a binding"};
    private readonly ComboBox group=new(){Dock=DockStyle.Top,DropDownStyle=ComboBoxStyle.DropDownList,AccessibleName="Binding category"};
    private static readonly BindingItem[] Items=BuildItems();
    internal string? ChosenAction {get;private set;}
    internal BindingPicker(string current)
    {
        Text="Choose a binding";Size=new Size(480,560);MinimumSize=new Size(360,360);StartPosition=FormStartPosition.CenterParent;Padding=new Padding(20);
        group.Items.AddRange(["Keys","Mouse"]);group.SelectedIndex=current.StartsWith("mouse:",StringComparison.Ordinal)?1:0;
        var actions=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=64,FlowDirection=FlowDirection.RightToLeft};
        var choose=new NovaButton{Text="Choose",Primary=true,Width=120,Height=44};
        var cancel=new NovaButton{Text="Cancel",Width=120,Height=44};
        void Apply(){if(choices.SelectedItem is BindingItem binding){ChosenAction=binding.Action;DialogResult=DialogResult.OK;Close();}}
        choose.Click+=(_,_)=>Apply();choices.DoubleClick+=(_,_)=>Apply();cancel.Click+=(_,_)=>{DialogResult=DialogResult.Cancel;Close();};
        actions.Controls.Add(choose);actions.Controls.Add(cancel);Controls.Add(choices);Controls.Add(search);Controls.Add(group);Controls.Add(actions);
        AcceptButton=choose;CancelButton=cancel;search.TextChanged+=(_,_)=>RefreshChoices(current);group.SelectedIndexChanged+=(_,_)=>RefreshChoices(current);
        NovaDesign.Apply(this);RefreshChoices(current);
    }
    private void RefreshChoices(string current)
    {
        choices.Items.Clear();choices.Items.AddRange(Items.Where(b=>b.Group==group.Text && (b.Label.Contains(search.Text,StringComparison.OrdinalIgnoreCase)||b.Action.Contains(search.Text,StringComparison.OrdinalIgnoreCase))).Cast<object>().ToArray());
        for(var i=0;i<choices.Items.Count;i++)if(((BindingItem)choices.Items[i]).Action==current){choices.SelectedIndex=i;break;}
    }
    private static BindingItem[] BuildItems()
    {
        List<BindingItem> values=[];
        foreach(var (code,label) in new[]{(32,"Space"),(13,"Enter"),(27,"Escape"),(9,"Tab"),(8,"Backspace"),(16,"Shift"),(17,"Ctrl"),(18,"Alt"),(37,"Left arrow"),(38,"Up arrow"),(39,"Right arrow"),(40,"Down arrow"),(46,"Delete"),(36,"Home"),(35,"End")})values.Add(new($"key:{code}",label,"Keys"));
        for(var c='A';c<='Z';c++)values.Add(new($"key:{(int)c}",c.ToString(),"Keys"));
        for(var i=0;i<=9;i++)values.Add(new($"key:{48+i}",i.ToString(),"Keys"));
        for(var i=1;i<=12;i++)values.Add(new($"key:{111+i}",$"F{i}","Keys"));
        foreach(var button in new[]{"left","right","middle"})values.Add(new("mouse:"+button,char.ToUpperInvariant(button[0])+button[1..]+" click","Mouse"));
        return values.ToArray();
    }
}
