using Nova.Core;
using Nova.Host;
using Nova.Gamepad.Windows;
using Control = System.Windows.Forms.Control;

namespace Nova.Desktop;

internal readonly record struct GamepadSetupState(bool Connected,bool Available,bool Capable,bool XboxOutput,bool InputArmed,string? Failure=null);
internal sealed record GamepadSetupActions(Action ConnectPhone,Func<IWin32Window,Task<bool>> Start,Func<Task> Stop,Action<OutputMode> SelectOutput,Action<bool> SetInput);

public sealed class GamepadPanel : UserControl
{
    private readonly Func<GamepadSetupState> readState;
    private readonly GamepadSetupActions actions;
    private readonly FlowLayoutPanel flow=new(){Name="xboxSetupFlow",Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(0,8,4,8)};
    private readonly Label heading=NovaDesign.Label("Your phone. Ready to play.",30,true);
    private readonly Label subtitle=NovaDesign.Label("Set up your Xbox controller in three simple steps.",15,false,NovaDesign.Muted);
    private readonly XboxSetupCard statusCard=new(){Name="xboxSetupStatus"};
    private readonly Label phoneStatus=NovaDesign.Label("Not connected",14,false,NovaDesign.Muted);
    private readonly Label xboxStatus=NovaDesign.Label("Off",14,false,NovaDesign.Muted);
    private readonly Panel phoneState=new(),xboxState=new();
    private readonly XboxSetupCard setup=new(){Name="xboxSetupSteps"};
    private readonly XboxSetupStep[] steps=[new(1,"Connect your phone","Scan the QR code in Connection."),new(2,"Start Xbox mode","Allow Windows permission when asked."),new(3,"Open the Xbox pad","Choose Xbox controller on your phone, then enable input on this PC.")];
    private readonly XboxControllerIllustration illustration=new();
    private readonly NovaButton primary=new(){Name="xboxSetupAction",Primary=true,Width=184,Height=48,Text="Connect phone",AccessibleName="Connect phone"};
    private readonly NovaButton detailsToggle=new(){Name="xboxSetupDetails",Text="▾  Details && troubleshooting",Leading=true,Height=48,AccessibleName="Show Xbox setup details"};
    private readonly FlowLayoutPanel details=new(){Name="xboxSetupDetailsContent",AutoSize=true,AutoSizeMode=AutoSizeMode.GrowAndShrink,FlowDirection=FlowDirection.TopDown,WrapContents=false,Visible=false,Padding=new Padding(16),BackColor=NovaDesign.Surface};
    private readonly ComboBox mode=new(){Name="xboxOutputMode",DropDownStyle=ComboBoxStyle.DropDownList,Width=380,AccessibleName="PC output mode"};
    private readonly NovaButton stop=new(){Name="stopXboxMode",Text="Stop Xbox mode",Width=192,Height=44,AccessibleName="Stop Xbox mode"};
    private readonly Label feedback=NovaDesign.Label("",14,false,NovaDesign.Waiting);
    private readonly Label failureDetail=NovaDesign.Label("",13,false,NovaDesign.Muted);
    private readonly Label tip=NovaDesign.Label("Choose Controller as the aiming input in games like COD.",13,false,NovaDesign.Muted);
    private bool busy,refreshing,layingOut,detailsOpen,error;
    private string? notice;

    public GamepadPanel(GamepadService service,Func<ControllerHost?> host,Action disarm,Action connectPhone,Action<bool> setInput)
        :this(()=>{var receiver=host();return new(receiver?.Connected==true,service.Available,receiver?.GamepadCapable==true,receiver?.Output=="gamepad",receiver?.InputArmed==true,service.LastFailure);},
            new(connectPhone,async owner=>
            {
                if(Environment.OSVersion.Version.Build<26100 || System.Runtime.InteropServices.RuntimeInformation.OSArchitecture!=System.Runtime.InteropServices.Architecture.X64)
                    throw new InvalidOperationException("Xbox mode needs Windows 11 x64 build 26100 or later.");
                var helper=Path.Combine(AppContext.BaseDirectory,"gamepad-helper","Nova.Gamepad.Helper.exe");
                if(!File.Exists(helper))throw new InvalidOperationException("Xbox support is missing. Use the complete Windows companion package.");
                if(MessageBox.Show(owner,"Xbox support uses HIDMaestro. It can install or update driver packages and adds a local signing certificate to Windows' machine My, Root and TrustedPublisher stores. Only the helper is elevated. Continue?","NOVA · Xbox support",MessageBoxButtons.OKCancel,MessageBoxIcon.Information,MessageBoxDefaultButton.Button2)!=DialogResult.OK)return false;
                await service.StartAsync(new(helper,InstallDriver:true));return true;
            },async()=>{disarm();host()?.SelectOutput(OutputMode.KeyboardMouse);await service.StopAsync();},
            output=>
            {
                var receiver=host()??throw new InvalidOperationException();
                if(output==OutputMode.Gamepad&&!receiver.GamepadCapable)throw new InvalidOperationException();
                disarm();receiver.SelectOutput(output);
            },setInput)) { }

    internal GamepadPanel(Func<GamepadSetupState> readState,GamepadSetupActions actions)
    {
        this.readState=readState;this.actions=actions;
        Name="xboxSetupPage";BackColor=NovaDesign.Background;AutoScaleMode=AutoScaleMode.Dpi;
        Controls.Add(flow);
        heading.Margin=new Padding(0,0,0,8);subtitle.Margin=new Padding(0,0,0,20);
        flow.Controls.Add(heading);flow.Controls.Add(subtitle);
        BuildStatus(phoneState,"Phone",phoneStatus,false);BuildStatus(xboxState,"Xbox mode",xboxStatus,true);
        statusCard.Controls.Add(phoneState);statusCard.Controls.Add(xboxState);flow.Controls.Add(statusCard);
        foreach(var step in steps)setup.Controls.Add(step);
        setup.Controls.Add(illustration);flow.Controls.Add(setup);
        feedback.Name="xboxSetupFeedback";feedback.Visible=false;flow.Controls.Add(feedback);
        flow.Controls.Add(detailsToggle);flow.Controls.Add(details);flow.Controls.Add(tip);
        details.Controls.Add(NovaDesign.Label("PC output",16,true));
        mode.Items.AddRange(["Keyboard + mouse","Xbox controller"]);NovaDesign.StyleCombo(mode);mode.SelectedIndex=0;details.Controls.Add(mode);
        Detail("Changing output releases all controls and turns input off.");
        details.Controls.Add(stop);
        Detail("Xbox mode is experimental. Starting it asks Windows for administrator permission and can install or update HIDMaestro drivers and a local signing certificate. Only the helper is elevated.");
        Detail("Stopping Xbox mode removes its virtual controller. Your keyboard and mouse layouts stay available.");
        details.Controls.Add(failureDetail);
        primary.Click+=async(_,_)=>await NextStep();
        stop.Click+=async(_,_)=>await StopMode();
        mode.SelectedIndexChanged+=(_,_)=>{if(!refreshing&&!busy)SelectOutput(mode.SelectedIndex==1?OutputMode.Gamepad:OutputMode.KeyboardMouse);};
        detailsToggle.Click+=(_,_)=>
        {
            detailsOpen=!detailsOpen;details.Visible=detailsOpen;
            detailsToggle.Text=(detailsOpen?"▴":"▾")+"  Details && troubleshooting";
            detailsToggle.AccessibleName=(detailsOpen?"Hide":"Show")+" Xbox setup details";LayoutContent();
        };
        flow.ClientSizeChanged+=(_,_)=>LayoutContent();SizeChanged+=(_,_)=>LayoutContent();
        RefreshState();
    }

    private void Detail(string text){var label=NovaDesign.Label(text,13,false,NovaDesign.Muted);label.Margin=new Padding(0,10,0,8);details.Controls.Add(label);}
    private static void BuildStatus(Panel parent,string title,Label value,bool controller)
    {
        parent.BackColor=NovaDesign.Surface;
        var icon=new XboxStatusIcon(controller){Dock=DockStyle.Left,Width=44};parent.Controls.Add(icon);
        var text=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,BackColor=NovaDesign.Surface,Padding=new Padding(10,0,0,0)};
        var label=NovaDesign.Label(title,16,true);label.Margin=new Padding(0,0,0,4);text.Controls.Add(label);value.Margin=Padding.Empty;text.Controls.Add(value);
        parent.Controls.Add(text);text.BringToFront();
    }

    private int Px(int value)=>(int)Math.Round(value*DeviceDpi/96f);
    private void LayoutContent()
    {
        if(layingOut||IsDisposed)return;
        layingOut=true;
        try
        {
            var width=Math.Max(Px(300),flow.ClientSize.Width-flow.Padding.Horizontal-Px(6));
            foreach(Control control in flow.Controls)
            {
                if(control is Label label){label.MaximumSize=new Size(width,0);continue;}
                control.Width=width;
            }
            statusCard.Height=Px(84);statusCard.Margin=new Padding(0,0,0,Px(20));
            var half=(width-Px(40))/2;
            phoneState.SetBounds(Px(20),Px(16),half,Px(52));xboxState.SetBounds(Px(20)+half,Px(16),half,Px(52));
            setup.Height=Px(292);setup.Margin=new Padding(0,0,0,Px(20));
            var showArt=width>=Px(720);var artWidth=showArt?Px(220):0;
            var rowsWidth=width-Px(40)-(showArt?artWidth+Px(24):0);
            for(var i=0;i<steps.Length;i++)steps[i].SetBounds(Px(20),Px(20+i*84),rowsWidth,Px(84));
            illustration.Visible=showArt;
            if(showArt)illustration.SetBounds(width-artWidth-Px(20),Px(24),artWidth,Px(244));
            detailsToggle.Margin=new Padding(0,0,0,Px(12));
            details.MaximumSize=new Size(width,0);details.MinimumSize=new Size(width,0);
            var detailWidth=Math.Max(Px(240),width-details.Padding.Horizontal-Px(8));
            foreach(Control control in details.Controls)
                if(control is Label label)label.MaximumSize=new Size(detailWidth,0);
            mode.Width=Math.Min(Px(380),detailWidth);
            tip.Margin=new Padding(0,Px(6),0,Px(12));
        }
        finally{layingOut=false;}
    }

    private async Task NextStep()
    {
        if(busy)return;
        var state=readState();notice=null;error=false;
        if(!state.Connected){actions.ConnectPhone();return;}
        if(!state.Available){await StartMode();return;}
        if(!state.Capable){actions.ConnectPhone();return;}
        if(!state.XboxOutput){SelectOutput(OutputMode.Gamepad);return;}
        try{actions.SetInput(!state.InputArmed);}
        catch(InvalidOperationException){notice="Input couldn't change. Check your connection and try again.";error=true;}
        RefreshState();
    }

    private async Task StartMode()
    {
        busy=true;notice="Starting Xbox mode — approve Windows permission if asked…";RefreshState();
        try{_ = await actions.Start(this);notice=null;}
        catch(Exception failure) when(failure is IOException or InvalidOperationException or OperationCanceledException or TimeoutException or System.ComponentModel.Win32Exception or UnauthorizedAccessException)
        {notice=failure is InvalidOperationException?failure.Message:"Xbox mode couldn't start. Check Windows permission and try again.";error=true;}
        finally{busy=false;RefreshState();}
    }
    private async Task StopMode()
    {
        if(busy)return;
        busy=true;notice="Stopping Xbox mode…";error=false;RefreshState();
        try{await actions.Stop();notice=null;}
        catch(Exception){notice="Xbox mode is still closing. Keep input off and try again.";error=true;}
        finally{busy=false;RefreshState();}
    }
    private void SelectOutput(OutputMode output)
    {
        notice=null;error=false;
        try{actions.SelectOutput(output);}
        catch(InvalidOperationException){notice="Start Xbox mode and connect an updated phone first.";error=true;}
        RefreshState();
    }

    public void RefreshState()
    {
        if(IsDisposed)return;
        var state=readState();var ready=state.Connected&&state.Available&&state.Capable&&state.XboxOutput;
        var stage=!state.Connected?0:ready?2:1;
        phoneStatus.Text=state.Connected?"Connected":"Not connected";phoneStatus.ForeColor=state.Connected?NovaDesign.Connected:NovaDesign.Muted;
        xboxStatus.Text=busy?"Please wait…":!state.Available?"Off":ready&&state.InputArmed?"Input on":ready?"Ready · input off":"Ready to set up";
        xboxStatus.ForeColor=ready&&state.InputArmed?NovaDesign.Connected:NovaDesign.Muted;
        steps[0].SetState(stage==0,state.Connected,"Scan the QR code in Connection.");
        var second=state.Available&&!state.Capable&&state.Connected?"Update NOVA on your phone, then reconnect.":state.Available&&!state.XboxOutput?"Choose Xbox output on this PC. Input stays off.":ready?"Xbox mode is ready on this PC.":"Allow Windows permission when asked.";
        steps[1].SetState(stage==1,ready,second);
        steps[2].SetState(stage==2,ready&&state.InputArmed,ready&&state.InputArmed?"Controller input is on. You're ready to play.":"Choose Xbox controller on your phone, then enable input on this PC.");
        if(primary.Parent!=steps[stage]){primary.Parent=steps[stage];primary.BringToFront();}
        primary.Text=busy?"Please wait…":stage==0?"Connect phone":!state.Available?"Start Xbox mode":!state.Capable?"Reconnect phone":!state.XboxOutput?"Use Xbox output":state.InputArmed?"Pause input":"Enable input";
        primary.AccessibleName=primary.Text;primary.Enabled=!busy;primary.Primary=!(ready&&state.InputArmed);primary.Invalidate();
        foreach(var step in steps)step.PerformLayout();
        stop.Visible=state.Available;stop.Enabled=!busy;mode.Enabled=!busy;
        refreshing=true;try{mode.SelectedIndex=state.XboxOutput?1:0;}finally{refreshing=false;}
        feedback.Text=notice??(!state.Available&&state.Failure!=null?"Xbox mode needs attention. Open Details below for help.":"");
        feedback.ForeColor=error||state.Failure!=null?NovaDesign.Waiting:NovaDesign.Muted;
        feedback.Visible=feedback.Text.Length>0;
        failureDetail.Text=state.Failure??"";failureDetail.Visible=failureDetail.Text.Length>0;
        LayoutContent();
    }

    protected override void OnDpiChangedAfterParent(EventArgs e){base.OnDpiChangedAfterParent(e);LayoutContent();}
}
