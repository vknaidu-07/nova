using Nova.Core;
using Nova.Host;
using Nova.Gamepad.Windows;

namespace Nova.Desktop;

public sealed class GamepadPanel : UserControl
{
    private readonly GamepadService service;
    private readonly Func<ControllerHost?> host;
    private readonly Action disarm;
    private readonly Label status=NovaDesign.Label("Xbox support is off",16,true);
    private readonly ComboBox mode=new(){DropDownStyle=ComboBoxStyle.DropDownList,Width=380};
    private readonly NovaButton start=new(){Text="Start Xbox support",Primary=true,Width=240,Height=48};
    private readonly NovaButton stop=new(){Text="Stop Xbox support",Width=240,Height=48};
    private bool busy,refreshing;
    public GamepadPanel(GamepadService service,Func<ControllerHost?> host,Action disarm)
    {
        this.service=service;this.host=host;this.disarm=disarm;
        var flow=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(20)};Controls.Add(flow);
        flow.Controls.Add(NovaDesign.Label("An Xbox controller. On your phone.",28,true));
        void Paragraph(string text){var label=NovaDesign.Label(text,14,false,NovaDesign.Muted);label.MaximumSize=new Size(660,0);label.Margin=new Padding(0,12,0,12);flow.Controls.Add(label);}
        Paragraph("Use analog sticks, independent triggers, A/B/X/Y and a D-pad in games that accept an Xbox-compatible controller. Your keyboard/mouse layouts remain available in their own output mode.");
        flow.Controls.Add(status);flow.Controls.Add(start);flow.Controls.Add(stop);
        Paragraph("Starting support asks Windows for administrator approval. The separate helper uses HIDMaestro's local driver; the normal NOVA receiver stays unprivileged. This is experimental beta support.");
        flow.Controls.Add(NovaDesign.Label("PC output",18,true));mode.Items.AddRange(["Keyboard + mouse","Xbox-compatible gamepad"]);NovaDesign.StyleCombo(mode);mode.SelectedIndex=0;flow.Controls.Add(mode);
        Paragraph("Connect your phone, select Xbox-compatible gamepad here, open the Xbox controller on your phone, then enable input on PC. Switching output releases controls and turns input off. Stopping Xbox support removes its virtual controller.");
        start.Click+=async(_,_)=>{
            if(busy)return;
            if(Environment.OSVersion.Version.Build<26100 || System.Runtime.InteropServices.RuntimeInformation.OSArchitecture!=System.Runtime.InteropServices.Architecture.X64){status.Text="Xbox support requires Windows 11 x64 build 26100 or later.";return;}
            var helper=Path.Combine(AppContext.BaseDirectory,"gamepad-helper","Nova.Gamepad.Helper.exe");
            if(!File.Exists(helper)){status.Text="This build is missing Xbox support. Use the complete Windows companion package.";return;}
            if(MessageBox.Show(this,"Xbox support uses HIDMaestro. It can install or update driver packages and adds a local signing certificate to Windows' machine My, Root and TrustedPublisher stores. Only the helper is elevated. Continue?","NOVA · Xbox support",MessageBoxButtons.OKCancel,MessageBoxIcon.Information,MessageBoxDefaultButton.Button2)!=DialogResult.OK)return;
            busy=true;RefreshState();status.Text="Starting Xbox support · approve Windows if asked…";
            try{await service.StartAsync(new(helper,InstallDriver:true));status.Text="Xbox controller ready · choose its output below";}
            catch(Exception error) when(error is IOException or InvalidOperationException or OperationCanceledException or TimeoutException or System.ComponentModel.Win32Exception or UnauthorizedAccessException){status.Text="Xbox support could not start. Check administrator approval and the driver setup.";}
            finally{busy=false;RefreshState();}
        };
        stop.Click+=async(_,_)=>{if(busy)return;busy=true;try{disarm();host()?.SelectOutput(OutputMode.KeyboardMouse);await service.StopAsync();status.Text="Xbox support stopped";}catch(Exception){status.Text="Xbox helper is still closing. Keep input off and retry.";}finally{busy=false;RefreshState();}};
        mode.SelectedIndexChanged+=(_,_)=>{
            if(refreshing||busy)return;
            try{var receiver=host()??throw new InvalidOperationException();if(mode.SelectedIndex==1&&!receiver.GamepadCapable)throw new InvalidOperationException();disarm();receiver.SelectOutput(mode.SelectedIndex==1?OutputMode.Gamepad:OutputMode.KeyboardMouse);status.Text="Output changed · input is off";}
            catch(InvalidOperationException){status.Text="Start Xbox support and connect an updated phone first.";}
            RefreshState();
        };
    }
    public void RefreshState()
    {
        if(IsDisposed)return;
        start.Enabled=!busy&&!service.Available;stop.Enabled=!busy&&service.Available;mode.Enabled=!busy;
        if(!busy&&service.Available)status.Text=host()?.InputArmed==true&&host()?.Output=="gamepad"?"Xbox controller · input on":host()?.Output=="gamepad"?"Xbox controller ready · input off":"Xbox controller ready · keyboard/mouse output selected";
        else if(!busy && service.LastFailure is string failure)status.Text=failure;
        else if(!busy && status.Text.StartsWith("Xbox controller",StringComparison.Ordinal))status.Text="Xbox support is off · start it here to use the pad";
        refreshing=true;mode.SelectedIndex=host()?.Output=="gamepad"?1:0;refreshing=false;
    }
}
