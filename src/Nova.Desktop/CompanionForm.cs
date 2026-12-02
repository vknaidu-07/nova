using QRCoder;
using System.Text.Json;
using System.Net;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using Nova.Core;
using Control = System.Windows.Forms.Control;
using Nova.Host;
using Nova.Gamepad.Windows;

namespace Nova.Desktop;

public sealed class CompanionForm : Form
{
    private readonly GamepadService gamepad=new();
    private readonly InputEngine engine;
    private readonly Label inputHint=NovaDesign.Label("Keyboard and mouse output goes to the focused game.",12,false,NovaDesign.Muted);
    private GamepadPanel gamepadPage=null!;
    private ControllerHost? host;
    private readonly Label state = new() { Text = "Starting secure receiver…", AutoSize = true };
    private readonly TextBox fingerprint = new() { ReadOnly = true, Width = 680 };
    private readonly TextBox address = new() { ReadOnly = true, Width = 680 };
    private readonly Label code = new() { Text = "Pairing closed", AutoSize = true, Font = NovaDesign.HeadingFont(26, true) };
    private readonly NovaCheckBox armed = new(asSwitch: true) { Text = "Enable real keyboard / mouse input", AutoSize = true, Enabled = false };
    private readonly InputTestPanel test = new();
    private readonly System.Windows.Forms.Timer timer = new() { Interval = 250 };
    private TaskCompletionSource<bool>? pending;
    private readonly Label request = new() { Text = "No pending phone", AutoSize = true };
    private readonly NovaButton approve = new() { Text = "Approve phone", Primary = true, Enabled = false, Width = 184, Height = 48, AccessibleName = "Approve phone connection" };
    private readonly NovaButton decline = new() { Text = "Decline", Enabled = false, Width = 112, Height = 48 };
    private bool closing;
    private readonly Label trustState=NovaDesign.Label("No remembered phones",12,false,NovaDesign.Muted);
    private readonly NovaButton allowReconnect=new(){Text="Allow reconnect",Width=172,Height=44};
    private readonly NovaButton resetIdentity=new(){Text="Reset saved connections",Width=240,Height=44,Visible=false};
    private readonly DesktopUpdates updates=new();
    private readonly CancellationTokenSource lifetime=new();
    private readonly Label updateState=NovaDesign.Label("Checking for updates…",14,false,NovaDesign.Muted);
    private readonly NovaButton updateAction=new(){Text="Check for updates",Width=208,Height=44};
    private DesktopRelease? availableUpdate;
    private bool updating;
    private static readonly int CurrentReleaseCode=int.Parse(typeof(CompanionForm).Assembly.GetCustomAttributes(typeof(System.Reflection.AssemblyMetadataAttribute),false).Cast<System.Reflection.AssemblyMetadataAttribute>().Single(a=>a.Key=="NovaReleaseCode").Value!,System.Globalization.CultureInfo.InvariantCulture);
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
    private NovaButton stopInput = null!;
    private NovaButton overviewAction = null!;
    private readonly ProgressBar qrLifetime = new() { Maximum = 120, Height = 6, Width = 288 };
    private readonly Label copyStatus = NovaDesign.Label("", 12, false, NovaDesign.Connected);
    private readonly Label realInputState = NovaDesign.Label("Real input off", 14, true);
    private readonly Label overviewInput = NovaDesign.Label("Real input off", 14, true);
    private readonly TextBox connectionDetail = new() { ReadOnly = true, Multiline = true, Width = 320, Height = 64 };
    private bool workspace;
    private int onboardingStep;
    private readonly Panel onboardingFooter=new(){Dock=DockStyle.Bottom,Height=72,Padding=new Padding(32,12,32,12)};

    public CompanionForm()
    {
        engine=new(new WindowsInputBackend(),gamepad);
        gamepad.Changed+=message=>{if(closing||IsDisposed||!IsHandleCreated)return;try{BeginInvoke(()=>{if(!gamepad.Available){try{host?.Arm(false);}catch{}armed.Checked=false;}Report(message);});}catch(InvalidOperationException){}};
        Text = "NOVA · Your phone. Your play space."; Width=1280;Height=900;MinimumSize=new Size(1024,760);
        Icon=NovaBrand.CreateIcon();Disposed+=(_,_)=>Icon?.Dispose();
        BackColor=NovaDesign.Background;ForeColor=NovaDesign.Text;Font=NovaDesign.Font();
        var heading=new Panel {Dock=DockStyle.Top,Height=88,Padding=new Padding(0,24,0,16)};
        pageTitle.Margin=Padding.Empty;pageTitle.Dock=DockStyle.Left;heading.Controls.Add(pageTitle);
        stopInput=NovaDesign.Button("Stop input",Stop);stopInput.Dock=DockStyle.Right;stopInput.Width=128;heading.Controls.Add(stopInput);
        connectionBadge.Dock=DockStyle.Right;connectionBadge.Width=192;connectionBadge.AutoSize=false;connectionBadge.TextAlign=ContentAlignment.MiddleCenter;heading.Controls.Add(connectionBadge);
        var main=new Panel {Dock=DockStyle.Fill,Padding=new Padding(32,0,32,24)};main.Controls.Add(pageHost);main.Controls.Add(onboardingFooter);main.Controls.Add(approvalBanner);main.Controls.Add(heading);
        Controls.Add(main);Controls.Add(navigation);
        BuildNavigation();
        BuildApprovalBanner();
        var editor=new ProfileEditor {BeforeChange=()=>{host?.Arm(false);armed.Checked=false;},SendToPhone=p=>host?.PushProfileAsync(p)??Task.FromException(new InvalidOperationException("Receiver is unavailable"))};
        ApplyTheme(editor);ApplyTheme(test);test.StyleLog();
        pages["Presets"]=new PresetBrowser(editor.InstallPreset,()=>{host?.Arm(false);armed.Checked=false;},CurrentReleaseCode);pages["Layouts"]=editor;pages["Connection"]=BuildConnection();pages["Input test"]=test;pages["Overview"]=BuildOverview();pages["Welcome"]=BuildWelcome();pages["Updates"]=BuildUpdates();
        pages["Help"]=new HelpPanel(()=>new DiagnosticSummary(System.Reflection.CustomAttributeExtensions.GetCustomAttribute<System.Reflection.AssemblyInformationalVersionAttribute>(typeof(CompanionForm).Assembly)?.InformationalVersion.Split('+')[0]??"NOVA",CurrentReleaseCode,host?.Connected==true,engine.Armed,engine.GamepadAvailable,engine.Output));
        gamepadPage=new GamepadPanel(gamepad,()=>host,()=>{host?.Arm(false);armed.Checked=false;});pages["Xbox controller"]=gamepadPage;
        var back=NovaDesign.Button("← Back",()=>ShowOnboarding(Math.Max(0,onboardingStep-1)));back.Dock=DockStyle.Left;
        next.Dock=DockStyle.Right;next.Click+=(_,_)=>{if(onboardingStep==0)ShowOnboarding(1);else if(host?.Connected==true){workspace=true;Navigate("Overview");}};
        stepLabel.Font=NovaDesign.Font(15,true);stepLabel.Dock=DockStyle.Fill;stepLabel.TextAlign=ContentAlignment.MiddleCenter;stepLabel.AutoSize=false;
        onboardingFooter.Controls.Add(stepLabel);onboardingFooter.Controls.Add(next);onboardingFooter.Controls.Add(back);
        approve.Click+=(_,_)=>pending?.TrySetResult(true);decline.Click+=(_,_)=>pending?.TrySetResult(false);
        armed.CheckedChanged+=(_,_)=>{try{host?.Arm(armed.Checked);}catch(Exception e){Report(e.Message);armed.Checked=false;}};
        networks.SelectedIndexChanged+=(_,_)=>{if(host!=null)RefreshInvitation();};
        timer.Tick+=(_,_)=>{
            if(pairingQr.Image!=null){if(host?.Pairing.IsOpen(DateTimeOffset.UtcNow)!=true)ClearInvitation("Invitation closed · refresh to reconnect");else invitationState.Text=$"Ready to scan · {Math.Max(0,(int)(invitationExpires-DateTimeOffset.UtcNow).TotalSeconds)}s remaining";}
            trustState.Text=$"{host?.RememberedPhones ?? 0} remembered phone(s) · reconnect {(host?.ReconnectAllowed==true ? "allowed" : "paused")}";
            allowReconnect.Enabled=host!=null && !host.ReconnectAllowed;
            armed.Enabled=host?.Connected==true;if(!engine.Armed)armed.Checked=false;
            if(pending?.Task.IsCompleted==true){pending=null;approve.Enabled=decline.Enabled=false;request.Text="No pending phone";}
            approvalBanner.Visible=pending!=null && !pending.Task.IsCompleted;
            qrLifetime.Visible = pairingQr.Image != null;
            if (qrLifetime.Visible)
                qrLifetime.Value = Math.Clamp((int)(invitationExpires - DateTimeOffset.UtcNow).TotalSeconds, 0, 120);
            test.SetArmed(engine.Armed);
            gamepadPage.RefreshState();
            armed.Text=engine.Output==OutputMode.Gamepad?"Enable Xbox gamepad input":"Enable real keyboard / mouse input";
            inputHint.Text=engine.Output==OutputMode.Gamepad?"Controller input goes to games using this Xbox-compatible pad.":"Keyboard and mouse output goes to the focused game.";
            var isConnected = host?.Connected == true;
            connectionBadge.Text = isConnected ? "● Connected" : "○ Not connected";
            connectionBadge.ForeColor = isConnected ? NovaDesign.Connected : NovaDesign.Muted;
            realInputState.Text = overviewInput.Text = engine.Armed ? "● Real input on" : "○ Real input off";
            realInputState.ForeColor = overviewInput.ForeColor = engine.Armed ? NovaDesign.Waiting : NovaDesign.Muted;
            if (stopInput.Danger != engine.Armed)
            {
                stopInput.Danger = engine.Armed;
                stopInput.Invalidate();
            }
            sessionLabel.Text = isConnected ? "Phone connected" : "No phone connected";
            overviewAction.Text = isConnected ? "Open layouts" : "Connect a phone";
            stopInput.Visible = workspace || onboardingStep != 0 || engine.Armed;
            connectionBadge.Visible = stopInput.Visible;
            if(!workspace&&onboardingStep==1){next.Enabled=host?.Connected==true;next.Text="Next  →";}
        };
        foreach(var c in new Control[]{armed,approve,decline,request,state,networks,invitationState,address,fingerprint,code}){c.Font=NovaDesign.Font();c.ForeColor=NovaDesign.Text;c.BackColor=NovaDesign.Background;}
        approve.BackColor=decline.BackColor=networks.BackColor=NovaDesign.Raised;
        request.Font=NovaDesign.HeadingFont(20,true);request.BackColor=NovaDesign.Raised;
        NovaDesign.StyleCombo(networks);

        Disposed+=(_,_)=>{foreach(var page in pages.Values)if(!page.IsDisposed)page.Dispose();};
        ShowOnboarding(0);
        Shown += async (_, _) => await Start();
        FormClosing += async (_, e) =>
        {
            if (closing) return;
            e.Cancel = true; closing = true; timer.Stop(); lifetime.Cancel(); pending?.TrySetResult(false);
            try { if (host != null) await host.DisposeAsync(); } catch (Exception error) { MessageBox.Show(error.Message, "NOVA shutdown"); }
            try{await gamepad.DisposeAsync();}catch(Exception error){MessageBox.Show(error.Message,"NOVA Xbox helper shutdown");}
            updates.Dispose(); UnregisterHotKey(Handle, 1); BeginInvoke(Close);
        };

    }
    private static void ApplyTheme(Control control)=>NovaDesign.Apply(control);
    private void BuildApprovalBanner()
    {
        var content=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=2,RowCount=1,BackColor=NovaDesign.Raised};
        content.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,100));content.ColumnStyles.Add(new ColumnStyle(SizeType.Absolute,320));
        var message=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,BackColor=NovaDesign.Raised};
        message.Controls.Add(NovaDesign.Label("Phone approval needed",14,true,NovaDesign.Waiting));
        request.Margin=new Padding(0,0,0,8);request.MaximumSize=new Size(600,0);message.Controls.Add(request);
        var help=NovaDesign.Label("Only approve a phone you recognize. Input stays off until you enable it.",12,false,NovaDesign.Muted);message.Controls.Add(help);
        message.SizeChanged+=(_,_)=>{var width=Math.Max(120,message.ClientSize.Width-8);request.MaximumSize=new Size(width,0);help.MaximumSize=new Size(width,0);};
        var actions=new FlowLayoutPanel{Dock=DockStyle.Fill,WrapContents=false,FlowDirection=FlowDirection.LeftToRight,BackColor=NovaDesign.Raised,Padding=new Padding(0,24,0,0)};
        actions.Controls.Add(decline);actions.Controls.Add(approve);content.Controls.Add(message,0,0);content.Controls.Add(actions,1,0);approvalBanner.Controls.Add(content);
    }
    private void BuildNavigation()
    {
        navigation.BackColor=NovaDesign.Surface;
        var top=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(16,24,16,16)};
        top.SizeChanged+=(_,_)=>{foreach(var link in links.Values)link.Width=Math.Max(128,top.ClientSize.Width-top.Padding.Horizontal-SystemInformation.VerticalScrollBarWidth-6);};
        top.Controls.Add(NovaBrand.Header(40,26));var tagline = NovaDesign.Label("Your phone. Your play space.",12,false,NovaDesign.Muted); tagline.MaximumSize = new Size(176, 0); top.Controls.Add(tagline);
        var icons = new Dictionary<string, Action<Graphics, Pen>>
        {
            ["Overview"] = (g, pen) =>
            {
                g.DrawRectangle(pen, 1, 1, 5, 5); g.DrawRectangle(pen, 10, 1, 5, 5);
                g.DrawRectangle(pen, 1, 10, 5, 5); g.DrawRectangle(pen, 10, 10, 5, 5);
            },
            ["Connection"] = (g, pen) =>
            {
                g.DrawArc(pen, 0, 3, 16, 14, 220, 100);
                g.DrawArc(pen, 4, 7, 8, 8, 220, 100);
                g.DrawEllipse(pen, 7, 13, 2, 2);
            },
            ["Layouts"] = (g, pen) =>
            {
                g.DrawRectangle(pen, 1, 2, 14, 12);
                g.DrawLine(pen, 10, 2, 10, 14);
            },
            ["Input test"] = (g, pen) =>
                g.DrawLines(pen, [new Point(0, 8), new Point(4, 8), new Point(7, 2), new Point(10, 14), new Point(13, 8), new Point(16, 8)])
        };
        icons["Presets"]=(g,pen)=>{g.DrawRectangle(pen,1,1,14,14);g.DrawLine(pen,8,4,8,12);g.DrawLine(pen,4,8,12,8);};
        icons["Updates"]=(g,pen)=>{g.DrawArc(pen,1,1,14,14,30,290);g.DrawLine(pen,15,1,15,6);};
        icons["Help"]=(g,pen)=>{g.DrawEllipse(pen,1,1,14,14);g.DrawLine(pen,8,6,8,10);g.DrawEllipse(pen,8,3,1,1);};
        icons["Xbox controller"]=(g,pen)=>{g.DrawRectangle(pen,1,4,14,9);g.DrawLine(pen,3,8,7,8);g.DrawLine(pen,5,6,5,10);g.DrawEllipse(pen,11,6,1,1);};
        foreach (var (title, icon) in icons)
        {
            var button = NovaDesign.Button(title, () => Navigate(title));
            button.AutoSize = false;
            button.Size = new Size(170, 48);
            button.Ghost = button.Leading = true;
            button.DrawIcon = icon;
            links[title] = button;
            top.Controls.Add(button);
        }
        var safety=new Panel{Dock=DockStyle.Bottom,Height=228,Padding=new Padding(16)};
        armed.AutoSize=false;armed.Dock=DockStyle.Top;armed.Height=64;safety.Controls.Add(armed);
        var hint=NovaDesign.Label("Emergency stop\nCtrl + Alt + F12",14,true);hint.Dock=DockStyle.Bottom;safety.Controls.Add(hint);
        var consequence=inputHint;
        consequence.Dock=DockStyle.Bottom;consequence.AutoSize=false;consequence.Height=48;safety.Controls.Add(consequence);
        realInputState.Dock=DockStyle.Top;realInputState.AutoSize=false;realInputState.Height=30;safety.Controls.Add(realInputState);realInputState.SendToBack();
        navigation.Controls.Add(top);navigation.Controls.Add(safety);
    }
    private Control BuildWelcome()
    {
        var grid=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=2,RowCount=1};grid.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,52));grid.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,48));
        var copy=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(24,64,32,24)};
        copy.Controls.Add(NovaBrand.Header(52,24));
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
        var qr=new SurfacePanel{Dock=DockStyle.Top,Height=368,Margin=new Padding(0,0,12,0)};
        qr.Controls.Add(pairingQr);
        void CenterQr() {
            var side = Math.Clamp(qr.ClientSize.Width - 24, 0, 288);
            pairingQr.SetBounds((qr.ClientSize.Width - side) / 2, 20, side, side);
        }
        qr.Resize += (_, _) => CenterQr();
        CenterQr();
        var caption=NovaDesign.Label("Scan with NOVA on your phone",14,true);caption.Dock=DockStyle.Bottom;caption.Height=64;caption.AutoSize=false;caption.TextAlign=ContentAlignment.MiddleCenter;qr.Controls.Add(caption);
        var instructions=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(16)};
        instructions.Controls.Add(NovaDesign.Label("Connect your phone",30,true));
        var steps = new Label{Text="01  Use the same Wi-Fi\n02  Open Connect PC → Scan PC QR\n03  Approve the request on this PC",Width=400,Height=96,Font=NovaDesign.Font(16),ForeColor=NovaDesign.Muted};
        instructions.Controls.Add(steps);
        networks.Width=320;instructions.Controls.Add(networks);instructions.Controls.Add(invitationState);instructions.Controls.Add(qrLifetime);
        var actions=new FlowLayoutPanel{AutoSize=true,WrapContents=true};actions.Controls.Add(NovaDesign.Button("Refresh QR",RefreshInvitation));actions.Controls.Add(NovaDesign.Button("Copy invitation",()=>{if (host?.Pairing.IsOpen(DateTimeOffset.UtcNow) == true && invitation.Length > 0)
            {
                Clipboard.SetText(invitation);
                copyStatus.Text = "Invitation copied";
            }}));instructions.Controls.Add(actions);instructions.Controls.Add(copyStatus);
        instructions.Controls.Add(trustState);
        allowReconnect.Click+=(_,_)=>{host?.AllowReconnect();Report("Remembered phones may reconnect. Input stays off.");};
        instructions.Controls.Add(allowReconnect);
        resetIdentity.Click+=async (_,_)=>{
            if(MessageBox.Show(this,"Reset NOVA's saved PC identity and remembered phones? Scan a new QR afterwards. Your layouts stay saved.","Reset connections",MessageBoxButtons.OKCancel,MessageBoxIcon.Question)!=DialogResult.OK)return;
            resetIdentity.Enabled=false;
            try {if(host!=null)await host.DisposeAsync();host=null;new ConnectionVault().Reset();networks.Items.Clear();await Start();}
            catch(Exception) {Report("Couldn't reset saved connections. Close and reopen NOVA, then try again.");}
            finally {resetIdentity.Enabled=true;}
        };
        instructions.Controls.Add(resetIdentity);
        instructions.Controls.Add(NovaDesign.Button("Forget remembered phones",()=>{
            if(MessageBox.Show(this,"Disconnect and forget all remembered phones? Your layouts will stay saved.","Forget phones",MessageBoxButtons.OKCancel,MessageBoxIcon.Question)==DialogResult.OK)
                try {host?.ForgetPhones();armed.Checked=false;} catch(Exception e){Report("Could not forget phones: "+e.Message);}
        }));
        var approvalHint=NovaDesign.Label("Approve a new phone in the banner above. Remembered phones reconnect automatically with real input off.",14,false,NovaDesign.Muted);approvalHint.MaximumSize=new Size(400,0);approvalHint.Margin=new Padding(0,24,0,8);instructions.Controls.Add(approvalHint);
        var details=new FlowLayoutPanel{AutoSize=true,FlowDirection=FlowDirection.TopDown,Visible=false,WrapContents=false};address.Width=fingerprint.Width=360;details.Controls.Add(address);details.Controls.Add(fingerprint);details.Controls.Add(code);
        connectionDetail.Font = new Font(FontFamily.GenericMonospace, 12, GraphicsUnit.Pixel);
        connectionDetail.BackColor = NovaDesign.Surface;
        connectionDetail.ForeColor = NovaDesign.Muted;
        details.Controls.Add(connectionDetail);
        var show = new NovaButton { Text = "Show connection details", AutoSize = true, MinimumSize = new Size(112, 44) };
        show.Click += (_, _) => {
            details.Visible = !details.Visible;
            show.Text = details.Visible ? "Hide connection details" : "Show connection details";
        };
        instructions.Controls.Add(show);instructions.Controls.Add(details);
        state.MaximumSize=new Size(400,0);state.Margin=new Padding(0,16,0,0);instructions.Controls.Add(state);
        instructions.Resize += (_, _) =>
        {
            var width = Math.Max(100, instructions.ClientSize.Width - instructions.Padding.Horizontal - 24);
            steps.Width = width;
            actions.MaximumSize = new Size(width, 0);
            details.MaximumSize = new Size(width, 0);
            qrLifetime.Width = Math.Min(288, width);
            networks.Width = Math.Min(320, width);
            address.Width = fingerprint.Width = Math.Min(360, width);
            connectionDetail.Width = Math.Min(360, width);
            state.MaximumSize = approvalHint.MaximumSize = new Size(width, 0);
        };
        outer.Controls.Add(qr,0,0);outer.Controls.Add(instructions,1,0);return outer;
    }
    private Control BuildOverview()
    {
        var column=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=1,RowCount=3};column.RowStyles.Add(new RowStyle(SizeType.Absolute,188));column.RowStyles.Add(new RowStyle(SizeType.Absolute,220));column.RowStyles.Add(new RowStyle(SizeType.Percent,100));
        var intro=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false};intro.Controls.Add(NovaDesign.Label("Ready when you are",36,true));intro.Controls.Add(sessionLabel);intro.Controls.Add(overviewInput);overviewAction=NovaDesign.Button("Connect a phone",()=>Navigate(host?.Connected==true?"Layouts":"Connection"),true);
        intro.Controls.Add(overviewAction);column.Controls.Add(intro,0,0);
        var cards=new TableLayoutPanel{Dock=DockStyle.Fill,ColumnCount=2};cards.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,50));cards.ColumnStyles.Add(new ColumnStyle(SizeType.Percent,50));
        Control Feature(string title,string description,string action,string destination){var p=new SurfacePanel{Dock=DockStyle.Fill,Margin=new Padding(0,0,16,0)};var flow=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false};flow.Controls.Add(NovaDesign.Label(title,24,true));flow.Controls.Add(new Label{Text=description,Dock=DockStyle.None,Width=240,Height=78,ForeColor=NovaDesign.Muted});flow.Controls.Add(NovaDesign.Button(action,()=>Navigate(destination),true));p.Controls.Add(flow);return p;}
        cards.Controls.Add(Feature("Layout studio","Build, import and customize layouts. Send a saved layout directly to your connected phone.","Open layouts  →","Layouts"),0,0);
        cards.Controls.Add(Feature("Input test","Check presses and releases before starting a game. Diagnostic mode keeps real input off.","Open test pad  →","Input test"),1,0);column.Controls.Add(cards,0,1);
        column.Controls.Add(NovaDesign.Label("Local by design  ·  Keyboard and mouse controller  ·  Beta 0.3",12,false,NovaDesign.Muted),0,2);return column;
    }
    private Control BuildUpdates()
    {
        var flow=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(20)};
        flow.Controls.Add(NovaDesign.Label("Keep NOVA up to date",30,true));
        var version=System.Reflection.CustomAttributeExtensions.GetCustomAttribute<System.Reflection.AssemblyInformationalVersionAttribute>(typeof(CompanionForm).Assembly)?.InformationalVersion.Split('+')[0] ?? "NOVA";
        flow.Controls.Add(NovaDesign.Label($"Windows companion · {version}",16,true));
        var help=NovaDesign.Label("Updates download over the internet. Choose Install when you are ready. NOVA releases all input before the installer opens.",14,false,NovaDesign.Muted);help.MaximumSize=new Size(640,0);flow.Controls.Add(help);
        updateState.MaximumSize=new Size(640,0);flow.Controls.Add(updateState);
        updateAction.Click+=async (_,_)=>{if(availableUpdate==null)await CheckForUpdates();else await InstallUpdate();};flow.Controls.Add(updateAction);
        flow.Controls.Add(NovaDesign.Label("On Android, open NOVA Settings → App updates. No USB cable needed.",14,false,NovaDesign.Muted));
        return flow;
    }
    private async Task CheckForUpdates()
    {
        if(updating || closing)return;
        updating=true;updateAction.Enabled=false;updateState.Text="Checking for updates…";
        try {
            availableUpdate=await updates.CheckAsync(CurrentReleaseCode,lifetime.Token);
            updateState.Text=availableUpdate==null ? "You have the latest version." : $"{availableUpdate.VersionName} is available.\n{availableUpdate.Notes}";
            updateAction.Text=availableUpdate==null ? "Check for updates" : "Download and install";
            links["Updates"].Text=availableUpdate==null ? "Updates" : "Updates  •";
        }catch(OperationCanceledException) {if(!closing)updateState.Text="Check timed out. Try again.";}
        catch(Exception) {updateState.Text="Couldn't check for updates. Check your internet connection and try again.";}
        finally {updating=false;if(!closing)updateAction.Enabled=true;}
    }
    private async Task InstallUpdate()
    {
        var release=availableUpdate;if(release==null || updating || closing)return;
        if(MessageBox.Show(this,$"Download and install NOVA {release.VersionName}?\n\nNOVA will disconnect your phone and close before installation. The beta Windows installer is currently unsigned; Windows may ask you to confirm it.","Update NOVA",MessageBoxButtons.OKCancel,MessageBoxIcon.Question)!=DialogResult.OK)return;
        updating=true;updateAction.Enabled=false;updateState.Text="Downloading and verifying the installer…";
        try {
            var directory=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NOVA","updates");
            var installer=await updates.DownloadAsync(release,directory,lifetime.Token);
            Stop();
            System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(installer){UseShellExecute=true});
            Close();
        }catch(OperationCanceledException) {if(!closing)updateState.Text="Update cancelled.";}
        catch(Exception) {updateState.Text="Update wasn't installed. Verification or download failed. You can try again.";}
        finally {updating=false;if(!closing)updateAction.Enabled=true;}
    }
    private void ShowOnboarding(int step){workspace=false;onboardingStep=step;stopInput.Visible=connectionBadge.Visible=step!=0||engine.Armed;navigation.Visible=false;onboardingFooter.Visible=true;pageTitle.Text=step==0?"Welcome to NOVA":"Connect your PC";stepLabel.Text=step==0?"[01 Welcome]     02 Connect     03 Play":"01 Welcome     [02 Connect]     03 Play";next.Enabled=step==0||host?.Connected==true;ShowContent(step==0?"Welcome":"Connection");}
    private void Navigate(string key){workspace=true;stopInput.Visible=connectionBadge.Visible=true;navigation.Visible=true;onboardingFooter.Visible=false;pageTitle.Text=key;foreach(var (name,button) in links){button.Selected=name==key;button.Invalidate();}ShowContent(key);}
    private void ShowContent(string key){pageHost.SuspendLayout();pageHost.Controls.Clear();var page=pages[key];page.Dock=DockStyle.Fill;pageHost.Controls.Add(page);pageHost.ResumeLayout();if(page is PresetBrowser browser)_=browser.EnsureLoadedAsync();}
    private async Task Start()
    {
        try
        {
            var vault=new ConnectionVault();
            host = new ControllerHost(engine, ApprovePhone, Report,vault.LoadIdentity(),vault.LoadDevices());
            await host.StartAsync();
            fingerprint.Text = host.Fingerprint;
            var ips = Dns.GetHostAddresses(Dns.GetHostName()).Where(x => x.AddressFamily == AddressFamily.InterNetwork && !IPAddress.IsLoopback(x));
            address.Text = string.Join("    ", ips.Select(x => $"{x}:47777"));
            foreach (var ip in ips) networks.Items.Add($"{ip}:47777");
            if (networks.Items.Count > 0) networks.SelectedIndex = 0;
            else invitationState.Text = "No network address. Connect to Wi-Fi first.";
            if (!RegisterHotKey(Handle, 1, 0x0001 | 0x0002 | 0x4000, 0x7B)) Report("Global stop shortcut unavailable; use Stop input.");
            timer.Start();
            resetIdentity.Visible=false;
            if(host.RememberedPhones>0)Navigate("Overview");
            _=CheckForUpdates();
        }
        catch (Exception e) { resetIdentity.Visible=true;Report($"Could not start receiver: {e.Message}"); }
    }
    private void ClearInvitation(string text)
    {
        var previous = pairingQr.Image; pairingQr.Image = null; previous?.Dispose();
        invitation = ""; copyStatus.Text = ""; invitationState.ForeColor = NovaDesign.Muted; invitationState.Text = text; code.Text = "Pairing closed";
    }
    private void RefreshInvitation()
    {
        if (host == null || networks.SelectedItem is not string endpoint) return;
        try {
            copyStatus.Text = "";
            var now = DateTimeOffset.UtcNow;
            code.Text = host.Pairing.Open(now); invitationExpires = now.AddMinutes(2);
            invitation = JsonSerializer.Serialize(new { type = "nova-pair", v = 1, host = endpoint, pin = host.Fingerprint, code = code.Text, expires = invitationExpires.ToUnixTimeSeconds() });
            using var data = QRCodeGenerator.GenerateQrCode(invitation, QRCodeGenerator.ECCLevel.M);
            using var renderer = new PngByteQRCode(data);
            using var bytes = new MemoryStream(renderer.GetGraphic(8));
            using var decoded = Image.FromStream(bytes);
            var previous = pairingQr.Image; pairingQr.Image = new Bitmap(decoded); previous?.Dispose();
            invitationState.Text = "Ready to scan · 2 minutes";
            invitationState.ForeColor = NovaDesign.Waiting;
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
        ClearInvitation("Stopped · choose Allow reconnect or refresh QR");
        try { host?.EmergencyStop(); } catch (Exception e) { Report($"Release error: {e.Message}"); }
        armed.Checked = false;
    }
    private void Report(string message)
    {
        if (IsDisposed || Disposing) return;
        if (InvokeRequired) { BeginInvoke(() => Report(message)); return; }
        test.Report(message);
        if (InputTestPanel.IsMouseTelemetry(message)) return;
        connectionDetail.Text = message;
        state.Text = message switch
        {
            var text when text.StartsWith("Session ended:", StringComparison.Ordinal) => "The phone session ended. Remembered phones reconnect automatically with input off.",
            var text when text.StartsWith("Could not start receiver:", StringComparison.Ordinal) => "The receiver could not start. Check Connection details and restart NOVA.",
            var text when text.StartsWith("Release error:", StringComparison.Ordinal) => "NOVA could not release input. Check Connection details.",
            _ => message
        };
    }
    protected override void WndProc(ref Message m) { if (m.Msg == 0x312 && m.WParam == 1) Stop(); base.WndProc(ref m); }
    [DllImport("user32.dll", SetLastError = true)] private static extern bool RegisterHotKey(IntPtr hwnd, int id, uint modifiers, uint key);
    [DllImport("user32.dll")] private static extern bool UnregisterHotKey(IntPtr hwnd, int id);
}
