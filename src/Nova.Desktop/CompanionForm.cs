using QRCoder;
using System.Text.Json;
using System.Net;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using Nova.Core;
using Control = System.Windows.Forms.Control;
using Nova.Host;

namespace Nova.Desktop;

public sealed class CompanionForm : Form
{
    private readonly InputEngine engine = new(new WindowsInputBackend());
    private ControllerHost? host;
    private readonly Label state = new() { Text = "Starting secure receiver…", AutoSize = true };
    private readonly TextBox fingerprint = new() { ReadOnly = true, Width = 680 };
    private readonly TextBox address = new() { ReadOnly = true, Width = 680 };
    private readonly Label code = new() { Text = "Pairing closed", AutoSize = true, Font = NovaDesign.HeadingFont(26, true) };
    private readonly NovaCheckBox armed = new() { Text = "Enable real keyboard / mouse input", AutoSize = true };
    private readonly ListBox log = new() { Width = 680, Height = 160 };
    private readonly System.Windows.Forms.Timer timer = new() { Interval = 250 };
    private TaskCompletionSource<bool>? pending;
    private readonly Label request = new() { Text = "No pending phone", AutoSize = true };
    private readonly NovaButton approve = new() { Text = "Approve phone", Primary = true, Enabled = false, Width = 184, Height = 48, AccessibleName = "Approve phone connection" };
    private readonly NovaButton decline = new() { Text = "Decline", Enabled = false, Width = 112, Height = 48 };
    private bool closing;
    private readonly PictureBox pairingQr = new() { Width = 288, Height = 288, SizeMode = PictureBoxSizeMode.Zoom, BackColor = Color.White, AccessibleName = "Scan this QR in NOVA on your phone" };
    private readonly ComboBox networks = new() { Width = 300, DropDownStyle = ComboBoxStyle.DropDownList };
    private readonly Label invitationState = new() { AutoSize = true, Text = "Preparing QR..." };
    private DateTimeOffset invitationExpires;
    private string invitation = "";

    private readonly SurfacePanel approvalBanner=new(){Dock=DockStyle.Top,Height=152,Visible=false,Padding=new Padding(24,16,24,16)};
    private readonly Panel pageHost=new(){Dock=DockStyle.Fill};
    private readonly Panel navigation=new(){Dock=DockStyle.Left,Width=208};
    private readonly Label pageTitle=NovaDesign.Label("Welcome",24,true);
    private readonly Label connectionBadge=NovaDesign.Label("Not connected",12,false,NovaDesign.Muted);
    private readonly Dictionary<string,Control> pages=[];
    private readonly Dictionary<string,NovaButton> links=[];
    private readonly NovaButton next=new(){Text="Next  →",Primary=true,Width=144,Height=44};
    private readonly Label stepLabel=NovaDesign.Label("01  Welcome",12,false,NovaDesign.Muted);
    private readonly Label sessionLabel=NovaDesign.Label("Connect a phone to begin",16,true);
    private bool workspace;
    private int onboardingStep;
    private readonly Panel onboardingFooter=new(){Dock=DockStyle.Bottom,Height=72,Padding=new Padding(32,12,32,12)};

    public CompanionForm()
    {
        Text = "NOVA · Your Phone. Your Controls. Your Game."; Width=1280;Height=900;MinimumSize=new Size(1024,760);
        BackColor=NovaDesign.Background;ForeColor=NovaDesign.Text;Font=NovaDesign.Font();
        var heading=new Panel {Dock=DockStyle.Top,Height=88,Padding=new Padding(32,24,32,16)};
        pageTitle.Dock=DockStyle.Left;heading.Controls.Add(pageTitle);
        var stop=NovaDesign.Button("Stop input",Stop);stop.Danger=true;stop.Dock=DockStyle.Right;stop.Width=128;heading.Controls.Add(stop);
        connectionBadge.Dock=DockStyle.Right;connectionBadge.Width=192;connectionBadge.AutoSize=false;connectionBadge.TextAlign=ContentAlignment.MiddleCenter;heading.Controls.Add(connectionBadge);
        var main=new Panel {Dock=DockStyle.Fill,Padding=new Padding(32,0,32,24)};main.Controls.Add(pageHost);main.Controls.Add(onboardingFooter);main.Controls.Add(approvalBanner);main.Controls.Add(heading);
        Controls.Add(main);Controls.Add(navigation);
        BuildNavigation();
        BuildApprovalBanner();
        var editor=new ProfileEditor {BeforeChange=()=>{host?.Arm(false);armed.Checked=false;},SendToPhone=p=>host?.PushProfileAsync(p)??Task.FromException(new InvalidOperationException("Receiver is unavailable"))};
        var test=new InputTestPanel();ApplyTheme(editor);ApplyTheme(test);
        pages["Layouts"]=editor;pages["Connection"]=BuildConnection();pages["Input test"]=BuildDiagnostics(test);pages["Overview"]=BuildOverview();pages["Welcome"]=BuildWelcome();
        var back=NovaDesign.Button("← Back",()=>ShowOnboarding(Math.Max(0,onboardingStep-1)));back.Dock=DockStyle.Left;
        next.Dock=DockStyle.Right;next.Click+=(_,_)=>{if(onboardingStep==0)ShowOnboarding(1);else if(host?.Connected==true){workspace=true;Navigate("Overview");}};
        stepLabel.Dock=DockStyle.Fill;stepLabel.TextAlign=ContentAlignment.MiddleCenter;stepLabel.AutoSize=false;
        onboardingFooter.Controls.Add(stepLabel);onboardingFooter.Controls.Add(next);onboardingFooter.Controls.Add(back);
        approve.Click+=(_,_)=>pending?.TrySetResult(true);decline.Click+=(_,_)=>pending?.TrySetResult(false);
        armed.CheckedChanged+=(_,_)=>{try{host?.Arm(armed.Checked);}catch(Exception e){Report(e.Message);armed.Checked=false;}};
        networks.SelectedIndexChanged+=(_,_)=>{if(host!=null)RefreshInvitation();};
        timer.Tick+=(_,_)=>{
            if(pairingQr.Image!=null){if(host?.Pairing.IsOpen(DateTimeOffset.UtcNow)!=true)ClearInvitation("Invitation closed · refresh to reconnect");else invitationState.Text=$"Ready to scan · {Math.Max(0,(int)(invitationExpires-DateTimeOffset.UtcNow).TotalSeconds)}s remaining";}
            armed.Enabled=host?.Connected==true;if(!engine.Armed)armed.Checked=false;
            if(pending?.Task.IsCompleted==true){pending=null;approve.Enabled=decline.Enabled=false;request.Text="No pending phone";}
            approvalBanner.Visible=pending!=null && !pending.Task.IsCompleted;
            connectionBadge.Text=engine.Armed?"● Live input":host?.Connected==true?"● Connected · test":"○ Not connected";
            connectionBadge.ForeColor=host?.Connected==true?NovaDesign.AccentHover:NovaDesign.Muted;
            sessionLabel.Text=host?.Connected==true?"Your phone is connected":"Your next session starts here";
            if(!workspace&&onboardingStep==1){next.Enabled=host?.Connected==true;next.Text="Next  →";}
        };
        foreach(var c in new Control[]{armed,approve,decline,request,state,networks,invitationState,address,fingerprint,code,log}){c.Font=NovaDesign.Font();c.ForeColor=NovaDesign.Text;c.BackColor=NovaDesign.Background;}
        approve.BackColor=decline.BackColor=networks.BackColor=NovaDesign.Raised;
        request.Font=NovaDesign.HeadingFont(20,true);request.BackColor=NovaDesign.Raised;
        NovaDesign.StyleCombo(networks);

        ShowOnboarding(0);
        Shown += async (_, _) => await Start();
        FormClosing += async (_, e) =>
        {
            if (closing) return;
            e.Cancel = true; closing = true; timer.Stop(); pending?.TrySetResult(false);
            try { if (host != null) await host.DisposeAsync(); } catch (Exception error) { MessageBox.Show(error.Message, "NOVA shutdown"); }
            UnregisterHotKey(Handle, 1); BeginInvoke(Close);
        };

    }
    private static void ApplyTheme(Control control)=>NovaDesign.Apply(control);
    private void BuildApprovalBanner()
    {
        var content=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=2,RowCount=1,BackColor=NovaDesign.Raised};
        content.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,100));content.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute,320));
        var message=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,BackColor=NovaDesign.Raised};
        message.Controls.Add(NovaDesign.Label("Phone approval needed",14,true,NovaDesign.AccentHover));
        request.Margin=new Padding(0,0,0,8);request.MaximumSize=new Size(600,0);message.Controls.Add(request);
        var help=NovaDesign.Label("Only approve a phone you recognize. Input stays off until you enable it.",12,false,NovaDesign.Muted);message.Controls.Add(help);
        message.SizeChanged+=(_,_)=>{var width=Math.Max(120,message.ClientSize.Width-8);request.MaximumSize=new Size(width,0);help.MaximumSize=new Size(width,0);};
        var actions=new FlowLayoutPanel{Dock=DockStyle.Fill,WrapContents=false,FlowDirection=FlowDirection.LeftToRight,BackColor=NovaDesign.Raised,Padding=new Padding(0,24,0,0)};
        actions.Controls.Add(decline);actions.Controls.Add(approve);content.Controls.Add(message,0,0);content.Controls.Add(actions,1,0);approvalBanner.Controls.Add(content);
    }
    private void BuildNavigation()
    {
        navigation.BackColor=NovaDesign.Surface;
        var top=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,Padding=new Padding(16,24,16,16)};
        top.Controls.Add(NovaDesign.Label("NOVA",30,true,NovaDesign.Accent));top.Controls.Add(NovaDesign.Label("Your play space",12,false,NovaDesign.Muted));
        foreach(var title in new[]{"Overview","Connection","Layouts","Input test"}){var key=title;var button=NovaDesign.Button(title,()=>Navigate(key));button.Width=176;button.Height=48;button.Ghost=true;links[key]=button;top.Controls.Add(button);}
        var safety=new Panel{Dock=DockStyle.Bottom,Height=160,Padding=new Padding(16)};
        armed.AutoSize=false;armed.Dock=DockStyle.Top;armed.Height=64;safety.Controls.Add(armed);
        var hint=NovaDesign.Label("Emergency stop\nCtrl + Alt + F12",12,false,NovaDesign.Muted);hint.Dock=DockStyle.Bottom;safety.Controls.Add(hint);
        navigation.Controls.Add(top);navigation.Controls.Add(safety);
    }
    private Control BuildWelcome()
    {
        var grid=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=2,RowCount=1};grid.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,52));grid.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,48));
        var copy=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(24,64,32,24)};
        copy.Controls.Add(NovaDesign.Label("NOVA",14,true,NovaDesign.AccentHover));
        var welcomeText=new WelcomeHeading();copy.Controls.Add(welcomeText);
        copy.SizeChanged+=(_,_)=>{welcomeText.Width=Math.Max(220,copy.ClientSize.Width-copy.Padding.Horizontal-8);};
        copy.Controls.Add(new Label{Text="Connect your phone, choose a layout and make the controls your own.",Width=400,Height=80,Font=NovaDesign.Font(18),ForeColor=NovaDesign.Muted});
        copy.Controls.Add(NovaDesign.Button("Connect a phone  →",()=>ShowOnboarding(1),true));
        copy.Controls.Add(NovaDesign.Button("Open layout studio",()=>{workspace=true;Navigate("Layouts");}));
        var preview=new Panel{Dock=DockStyle.Fill,Padding=new Padding(16,64,16,64)};using var resource=typeof(CompanionForm).Assembly.GetManifestResourceStream("Nova.DualSensePreset")!;using var reader=new StreamReader(resource);
        preview.Controls.Add(new LayoutPreview(ProfileJson.Decode(reader.ReadToEnd())){Dock=DockStyle.Fill});
        grid.Controls.Add(copy,0,0);grid.Controls.Add(preview,1,0);return grid;
    }
    private Control BuildConnection()
    {
        var outer=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=2,RowCount=1};outer.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,42));outer.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,58));
        var qr=new SurfacePanel{Dock=DockStyle.Fill,Margin=new Padding(0,0,24,0)};pairingQr.Dock=DockStyle.Fill;qr.Controls.Add(pairingQr);
        var caption=NovaDesign.Label("Scan with NOVA on your phone",14,true);caption.Dock=DockStyle.Bottom;caption.Height=64;caption.AutoSize=false;caption.TextAlign=ContentAlignment.MiddleCenter;qr.Controls.Add(caption);
        var instructions=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(16)};
        instructions.Controls.Add(NovaDesign.Label("Connect your phone",30,true));
        instructions.Controls.Add(new Label{Text="01  Use the same Wi-Fi\n02  Open Connect → Scan PC QR\n03  Approve in the banner above",Width=400,Height=96,Font=NovaDesign.Font(16),ForeColor=NovaDesign.Muted});
        networks.Width=320;instructions.Controls.Add(networks);instructions.Controls.Add(invitationState);
        var actions=new FlowLayoutPanel{AutoSize=true,WrapContents=true,Width=400};actions.Controls.Add(NovaDesign.Button("Refresh QR",RefreshInvitation));actions.Controls.Add(NovaDesign.Button("Copy invitation",()=>{if(host?.Pairing.IsOpen(DateTimeOffset.UtcNow)==true&&invitation.Length>0)Clipboard.SetText(invitation);}));instructions.Controls.Add(actions);
        var approvalHint=NovaDesign.Label("When your phone asks to connect, approve it in the request banner above.",14,false,NovaDesign.Muted);approvalHint.MaximumSize=new Size(400,0);approvalHint.Margin=new Padding(0,24,0,8);instructions.Controls.Add(approvalHint);
        var details=new FlowLayoutPanel{AutoSize=true,FlowDirection=FlowDirection.TopDown,Visible=false,Width=400};address.Width=fingerprint.Width=360;details.Controls.Add(address);details.Controls.Add(fingerprint);details.Controls.Add(code);
        var show=new CheckBox{Text="Connection details",AutoSize=true,Margin=new Padding(0,24,0,8)};show.CheckedChanged+=(_,_)=>details.Visible=show.Checked;instructions.Controls.Add(show);instructions.Controls.Add(details);
        state.MaximumSize=new Size(400,0);state.Margin=new Padding(0,16,0,0);instructions.Controls.Add(state);
        outer.Controls.Add(qr,0,0);outer.Controls.Add(instructions,1,0);return outer;
    }
    private Control BuildOverview()
    {
        var column=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=1,RowCount=3};column.RowStyles.Add(new RowStyle(SizeType.Absolute,160));column.RowStyles.Add(new RowStyle(SizeType.Percent,100));column.RowStyles.Add(new RowStyle(SizeType.Absolute,80));
        var intro=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false};intro.Controls.Add(NovaDesign.Label("Ready when you are",36,true));intro.Controls.Add(sessionLabel);intro.Controls.Add(NovaDesign.Label("Keep the game in focus when live input is enabled.",14,false,NovaDesign.Muted));column.Controls.Add(intro,0,0);
        var cards=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=2};cards.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,50));cards.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,50));
        Control Feature(string title,string description,string action,string destination){var p=new SurfacePanel{Dock=DockStyle.Fill,Margin=new Padding(0,0,16,0)};var flow=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false};flow.Controls.Add(NovaDesign.Label(title,24,true));flow.Controls.Add(new Label{Text=description,Width=280,Height=96,ForeColor=NovaDesign.Muted});flow.Controls.Add(NovaDesign.Button(action,()=>Navigate(destination),true));p.Controls.Add(flow);return p;}
        cards.Controls.Add(Feature("Layout studio","Build, import and customize layouts. Send a saved layout directly to your connected phone.","Open layouts  →","Layouts"),0,0);
        cards.Controls.Add(Feature("Input test","Check presses and releases before starting a game. Diagnostic mode keeps real input off.","Open test pad  →","Input test"),1,0);column.Controls.Add(cards,0,1);
        column.Controls.Add(NovaDesign.Label("Local by design  ·  Keyboard and mouse controller  ·  Preview 0.2",12,false,NovaDesign.Muted),0,2);return column;
    }
    private Control BuildDiagnostics(Control test)
    {
        var split=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=1,RowCount=2};split.RowStyles.Add(new RowStyle(SizeType.Percent,70));split.RowStyles.Add(new RowStyle(SizeType.Percent,30));test.Dock=DockStyle.Fill;log.Dock=DockStyle.Fill;split.Controls.Add(test,0,0);split.Controls.Add(log,0,1);return split;
    }
    private void ShowOnboarding(int step){workspace=false;onboardingStep=step;navigation.Visible=false;onboardingFooter.Visible=true;pageTitle.Text=step==0?"Welcome to NOVA":"Connect your PC";stepLabel.Text=step==0?"01  Welcome     /     02  Connect     /     03  Play":"01  Welcome     /     02  Connect     /     03  Play";next.Enabled=step==0||host?.Connected==true;ShowContent(step==0?"Welcome":"Connection");}
    private void Navigate(string key){workspace=true;navigation.Visible=true;onboardingFooter.Visible=false;pageTitle.Text=key=="Layouts"?"Layout studio":key;foreach(var (name,button) in links){button.Selected=name==key;button.Invalidate();}ShowContent(key);}
    private void ShowContent(string key){pageHost.SuspendLayout();pageHost.Controls.Clear();var page=pages[key];page.Dock=DockStyle.Fill;pageHost.Controls.Add(page);pageHost.ResumeLayout();}
    private async Task Start()
    {
        try
        {
            host = new ControllerHost(engine, ApprovePhone, Report);
            await host.StartAsync();
            fingerprint.Text = host.Fingerprint;
            var ips = Dns.GetHostAddresses(Dns.GetHostName()).Where(x => x.AddressFamily == AddressFamily.InterNetwork && !IPAddress.IsLoopback(x));
            address.Text = string.Join("    ", ips.Select(x => $"{x}:47777"));
            foreach (var ip in ips) networks.Items.Add($"{ip}:47777");
            if (networks.Items.Count > 0) networks.SelectedIndex = 0;
            else invitationState.Text = "No network address. Connect to Wi-Fi first.";
            if (!RegisterHotKey(Handle, 1, 0x0001 | 0x0002 | 0x4000, 0x7B)) Report("Global stop shortcut unavailable; use the red stop button.");
            timer.Start();
        }
        catch (Exception e) { Report($"Could not start receiver: {e.Message}"); }
    }
    private void ClearInvitation(string text)
    {
        var previous = pairingQr.Image; pairingQr.Image = null; previous?.Dispose();
        invitation = ""; invitationState.Text = text; code.Text = "Pairing closed";
    }
    private void RefreshInvitation()
    {
        if (host == null || networks.SelectedItem is not string endpoint) return;
        try {
            var now = DateTimeOffset.UtcNow;
            code.Text = host.Pairing.Open(now); invitationExpires = now.AddMinutes(2);
            invitation = JsonSerializer.Serialize(new { type = "nova-pair", v = 1, host = endpoint, pin = host.Fingerprint, code = code.Text, expires = invitationExpires.ToUnixTimeSeconds() });
            using var data = QRCodeGenerator.GenerateQrCode(invitation, QRCodeGenerator.ECCLevel.M);
            using var renderer = new PngByteQRCode(data);
            using var bytes = new MemoryStream(renderer.GetGraphic(8));
            using var decoded = Image.FromStream(bytes);
            var previous = pairingQr.Image; pairingQr.Image = new Bitmap(decoded); previous?.Dispose();
            invitationState.Text = "Ready to scan - 2 minutes";
        } catch (Exception e) { host.Pairing.Close(); ClearInvitation("QR unavailable - " + e.Message); }
    }
    private Task<bool> ApprovePhone(string name)
    {
        var result = new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
        BeginInvoke(() => { pending = result; request.Text = $"Allow {name} to connect?"; approve.Enabled = decline.Enabled = true; });
        _ = result.Task.WaitAsync(TimeSpan.FromSeconds(29)).ContinueWith(t => { if (t.IsFaulted) result.TrySetResult(false); }, TaskScheduler.Default);
        return result.Task;
    }
    private void Stop()
    {
        pending?.TrySetResult(false);
        ClearInvitation("Stopped - refresh QR to reconnect");
        try { host?.EmergencyStop(); } catch (Exception e) { Report($"Release error: {e.Message}"); }
        armed.Checked = false;
    }
    private void Report(string message)
    {
        if (IsDisposed || Disposing) return;
        if (InvokeRequired) { BeginInvoke(() => Report(message)); return; }
        state.Text = message.Length > 95 ? message[..95] : message;
        if (log.Items.Count >= 200) log.Items.RemoveAt(0);
        log.Items.Add($"{DateTime.Now:HH:mm:ss} {message}"); log.TopIndex = log.Items.Count - 1;
    }
    protected override void WndProc(ref Message m) { if (m.Msg == 0x312 && m.WParam == 1) Stop(); base.WndProc(ref m); }
    [DllImport("user32.dll", SetLastError = true)] private static extern bool RegisterHotKey(IntPtr hwnd, int id, uint modifiers, uint key);
    [DllImport("user32.dll")] private static extern bool UnregisterHotKey(IntPtr hwnd, int id);
}
