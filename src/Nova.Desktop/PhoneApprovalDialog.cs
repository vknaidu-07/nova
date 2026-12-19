using System.Runtime.InteropServices;

namespace Nova.Desktop;

/// <summary>An owned, explicit decision for one existing pairing request.</summary>
public sealed class PhoneApprovalDialog : Form
{
    private readonly TaskCompletionSource<bool> decision;
    private readonly System.Windows.Forms.Timer refresh = new() { Interval = 100 };
    private readonly DateTimeOffset deadline;
    private readonly Label remaining = NovaDesign.Label("Waiting for your approval", 12, false, NovaDesign.Muted);
    private readonly NovaButton reject = new() { Name="rejectPhone", Text="Reject", Width=132, Height=48, AccessibleName="Reject phone connection", TabIndex=0 };
    private readonly NovaButton approve = new() { Name="approvePhone", Text="Approve phone", Primary=true, Width=192, Height=48, AccessibleName="Approve phone connection", TabIndex=1 };

    public PhoneApprovalDialog(string phoneName, TaskCompletionSource<bool> decision, DateTimeOffset deadline)
    {
        this.decision=decision;this.deadline=deadline;
        Text="Phone approval · NOVA";
        Name="PhoneApprovalDialog";AccessibleName="Phone connection approval";
        StartPosition=FormStartPosition.CenterParent;
        FormBorderStyle=FormBorderStyle.FixedDialog;
        MaximizeBox=false;MinimizeBox=false;ShowInTaskbar=false;
        AutoScaleMode=AutoScaleMode.Dpi;AutoScaleDimensions=new SizeF(96,96);
        ClientSize=new Size(560,388);
        BackColor=NovaDesign.Surface;ForeColor=NovaDesign.Text;Font=NovaDesign.Font();
        Icon=NovaBrand.CreateIcon();

        var layout=new TableLayoutPanel{Dock=DockStyle.Fill,Padding=new Padding(28,24,28,24),ColumnCount=1,RowCount=7,BackColor=NovaDesign.Surface};
        layout.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,100));
        foreach(var height in new[]{28,54,72,50,38})layout.RowStyles.Add(new RowStyle(SizeType.Absolute,height));
        layout.RowStyles.Add(new RowStyle(SizeType.Percent,100));
        layout.RowStyles.Add(new RowStyle(SizeType.Absolute,52));
        var caption=NovaDesign.Label("PHONE CONNECTION REQUEST",12,true,NovaDesign.Waiting);
        var title=NovaDesign.Label("Connect this phone?",28,true);
        var name=NovaDesign.Label(DisplayName(phoneName),22,true);
        name.Name="requestedPhoneName";name.AccessibleName=$"Phone requesting connection: {name.Text}";
        name.AutoEllipsis=true;
        name.UseMnemonic=false;name.AutoSize=false;name.Dock=DockStyle.Fill;
        var instruction=NovaDesign.Label("Approve only if you just requested this connection from your phone.",14,false,NovaDesign.Muted);
        instruction.AutoSize=false;instruction.Dock=DockStyle.Fill;
        var input=NovaDesign.Label("Real input stays off until you enable it in NOVA.",13,false,NovaDesign.Muted);
        input.AutoSize=false;input.Dock=DockStyle.Fill;
        remaining.Dock=DockStyle.Fill;remaining.AutoSize=false;
        var actions=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.RightToLeft,WrapContents=false,BackColor=NovaDesign.Surface,Padding=Padding.Empty};
        approve.Margin=Padding.Empty;reject.Margin=new Padding(0,0,12,0);
        actions.Controls.Add(approve);actions.Controls.Add(reject);
        layout.Controls.Add(caption,0,0);layout.Controls.Add(title,0,1);layout.Controls.Add(name,0,2);
        layout.Controls.Add(instruction,0,3);layout.Controls.Add(input,0,4);layout.Controls.Add(remaining,0,5);layout.Controls.Add(actions,0,6);
        Controls.Add(layout);

        // Enter must not accept a new phone accidentally. Tab/click to Approve is explicit.
        AcceptButton=reject;CancelButton=reject;
        approve.Click+=(_,_)=>Resolve(true);reject.Click+=(_,_)=>Resolve(false);
        refresh.Tick+=(_,_)=>RefreshDecision();
    }

    private static string DisplayName(string value)
    {
        var label=new string(value.Where(c=>!char.IsControl(c)).Take(64).ToArray());
        return string.IsNullOrWhiteSpace(label)?"Android phone":label;
    }

    protected override void OnHandleCreated(EventArgs e)
    {
        base.OnHandleCreated(e);
        if(OperatingSystem.IsWindowsVersionAtLeast(10,0,19041))
        {
            var dark=1;
            _=DwmSetWindowAttribute(Handle,20,ref dark,sizeof(int));
        }
    }

    [DllImport("dwmapi.dll")]
    private static extern int DwmSetWindowAttribute(IntPtr window,int attribute,ref int value,int size);

    protected override void OnShown(EventArgs e)
    {
        base.OnShown(e);
        if(decision.Task.IsCompleted){RefreshDecision();return;}
        reject.Select();refresh.Start();RefreshDecision();
    }

    private void Resolve(bool approved)
    {
        decision.TrySetResult(approved);
        RefreshDecision();
    }

    private void RefreshDecision()
    {
        if(decision.Task.IsCompleted)
        {
            refresh.Stop();
            DialogResult=decision.Task.IsCompletedSuccessfully && decision.Task.Result?DialogResult.Yes:DialogResult.No;
            Close();return;
        }
        var seconds=Math.Max(0,(int)Math.Ceiling((deadline-DateTimeOffset.UtcNow).TotalSeconds));
        remaining.Text=$"Waiting for approval · {seconds}s remaining";
    }

    protected override void OnFormClosing(FormClosingEventArgs e)
    {
        decision.TrySetResult(false);
        if(DialogResult is DialogResult.None or DialogResult.Cancel)DialogResult=DialogResult.No;
        base.OnFormClosing(e);
    }

    protected override void Dispose(bool disposing)
    {
        if(disposing){refresh.Dispose();Icon?.Dispose();}
        base.Dispose(disposing);
    }
}
