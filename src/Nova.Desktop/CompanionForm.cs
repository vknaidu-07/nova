using QRCoder;
using System.Text.Json;
using System.Net;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using Nova.Core;
using Nova.Host;

namespace Nova.Desktop;

public sealed class CompanionForm : Form
{
    private readonly InputEngine engine = new(new WindowsInputBackend());
    private ControllerHost? host;
    private readonly Label state = new() { Text = "Starting secure receiver…", AutoSize = true };
    private readonly TextBox fingerprint = new() { ReadOnly = true, Width = 680 };
    private readonly TextBox address = new() { ReadOnly = true, Width = 680 };
    private readonly Label code = new() { Text = "Pairing closed", AutoSize = true, Font = new Font("Consolas", 26, FontStyle.Bold) };
    private readonly CheckBox armed = new() { Text = "Enable real keyboard / mouse input", AutoSize = true };
    private readonly ListBox log = new() { Width = 680, Height = 160 };
    private readonly System.Windows.Forms.Timer timer = new() { Interval = 250 };
    private TaskCompletionSource<bool>? pending;
    private readonly Label request = new() { Text = "No pending phone", AutoSize = true };
    private readonly Button approve = new() { Text = "Approve phone", Enabled = false, AutoSize = true };
    private readonly Button decline = new() { Text = "Decline", Enabled = false, AutoSize = true };
    private bool closing;
    private readonly PictureBox pairingQr = new() { Width = 288, Height = 288, SizeMode = PictureBoxSizeMode.Zoom, BackColor = Color.White, AccessibleName = "Scan this QR in NOVA on your phone" };
    private readonly ComboBox networks = new() { Width = 300, DropDownStyle = ComboBoxStyle.DropDownList };
    private readonly Label invitationState = new() { AutoSize = true, Text = "Preparing QR..." };
    private DateTimeOffset invitationExpires;
    private string invitation = "";

    public CompanionForm()
    {
        Text = "NOVA · Your Phone. Your Controls. Your Game."; Width = 900; Height = 850; MinimumSize = new Size(860, 800);
        BackColor = Color.FromArgb(19, 23, 30); ForeColor = Color.White; Font = new Font("Segoe UI", 10);
        var panel = new FlowLayoutPanel { Dock = DockStyle.Fill, FlowDirection = FlowDirection.TopDown, WrapContents = false, AutoScroll = true, Padding = new Padding(24) };
        var tabs = new TabControl { Dock = DockStyle.Fill };
        var connectionTab = new TabPage("Connection"); connectionTab.Controls.Add(panel);
        var editorTab = new TabPage("Profiles & layouts");
        var editor = new ProfileEditor { BeforeChange = () => { host?.Arm(false); armed.Checked = false; }, SendToPhone = p => host?.PushProfileAsync(p) ?? Task.FromException(new InvalidOperationException("Receiver is unavailable")) };
        var testTab = new TabPage("Input test"); testTab.Controls.Add(new InputTestPanel());
        editorTab.Controls.Add(editor); tabs.TabPages.Add(connectionTab); tabs.TabPages.Add(editorTab); tabs.TabPages.Add(testTab); Controls.Add(tabs);
        panel.Controls.Add(new Label { Text = "N O V A", Font = new Font("Segoe UI", 30, FontStyle.Bold), AutoSize = true, ForeColor = Color.Cyan });
        panel.Controls.Add(state);
        panel.Controls.Add(new Label { Text = "1  Same Wi-Fi    >    2  Scan PC QR on phone    >    3  Approve below", AutoSize = true });
        var pairingRow = new FlowLayoutPanel { Width = 690, Height = 350, WrapContents = false };
        pairingRow.Controls.Add(pairingQr);
        var instructions = new FlowLayoutPanel { Width = 355, Height = 340, FlowDirection = FlowDirection.TopDown, WrapContents = false, Padding = new Padding(12) };
        instructions.Controls.Add(new Label { Text = "CONNECT YOUR PHONE", Font = new Font("Segoe UI", 15, FontStyle.Bold), AutoSize = true });
        instructions.Controls.Add(new Label { Text = "NOVA > Connect > Scan PC QR.\nApprove your phone below.", Width = 315, Height = 55 });
        instructions.Controls.Add(networks); instructions.Controls.Add(invitationState);
        var pair = new Button { Text = "Refresh QR (valid 2 minutes)", AutoSize = true };
        pair.Click += (_, _) => RefreshInvitation(); instructions.Controls.Add(pair);
        var copyInvite = new Button { Text = "Copy pairing invitation", AutoSize = true };
        copyInvite.Click += (_, _) => { if (host?.Pairing.IsOpen(DateTimeOffset.UtcNow) == true && invitation.Length > 0) Clipboard.SetText(invitation); };
        instructions.Controls.Add(copyInvite);
        instructions.Controls.Add(new Label { Text = "One-use QR. Scan only your own PC.", Width = 315, Height = 45 });
        pairingRow.Controls.Add(instructions); panel.Controls.Add(pairingRow);
        var advanced = new CheckBox { Text = "Show connection details", AutoSize = true };
        var details = new FlowLayoutPanel { AutoSize = true, FlowDirection = FlowDirection.TopDown, Visible = false };
        details.Controls.Add(address); details.Controls.Add(fingerprint); details.Controls.Add(code);
        advanced.CheckedChanged += (_, _) => details.Visible = advanced.Checked; panel.Controls.Add(advanced); panel.Controls.Add(details);
        networks.SelectedIndexChanged += (_, _) => { if (host != null) RefreshInvitation(); };
        panel.Controls.Add(request);
        approve.Click += (_, _) => pending?.TrySetResult(true); decline.Click += (_, _) => pending?.TrySetResult(false);
        var decisions = new FlowLayoutPanel { AutoSize = true }; decisions.Controls.Add(approve); decisions.Controls.Add(decline); panel.Controls.Add(decisions);
        panel.Controls.Add(armed);
        armed.CheckedChanged += (_, _) => { try { host?.Arm(armed.Checked); } catch (Exception e) { Report(e.Message); armed.Checked = false; } };
        var stop = new Button { Text = "EMERGENCY STOP  ·  Ctrl + Alt + F12", AutoSize = true, BackColor = Color.DarkRed, ForeColor = Color.White };
        stop.Click += (_, _) => Stop(); panel.Controls.Add(stop);
        panel.Controls.Add(new Label { Text = "Diagnostic events · starts disarmed · stop before switching games", AutoSize = true }); panel.Controls.Add(log);
        timer.Tick += (_, _) => {
            if (pairingQr.Image != null) {
                if (host?.Pairing.IsOpen(DateTimeOffset.UtcNow) != true) ClearInvitation("QR closed - refresh to pair again");
                else invitationState.Text = $"Scan within {Math.Max(0, (int)(invitationExpires-DateTimeOffset.UtcNow).TotalSeconds)} seconds";
            }
            armed.Enabled = host?.Connected == true; if (!engine.Armed) armed.Checked = false; if (pending?.Task.IsCompleted == true) { pending = null; approve.Enabled = decline.Enabled = false; request.Text = "No pending phone"; } };
        Shown += async (_, _) => await Start();
        FormClosing += async (_, e) =>
        {
            if (closing) return;
            e.Cancel = true; closing = true; timer.Stop(); pending?.TrySetResult(false);
            try { if (host != null) await host.DisposeAsync(); } catch (Exception error) { MessageBox.Show(error.Message, "NOVA shutdown"); }
            UnregisterHotKey(Handle, 1); BeginInvoke(Close);
        };
        ApplyTheme(this);
    }
    private static void ApplyTheme(System.Windows.Forms.Control control)
    {
        if (control is TabControl) control.ForeColor = Color.Black;
        else
        {
            control.ForeColor = Color.White;
            if (control is TextBox or ListBox or ComboBox or NumericUpDown) control.BackColor = Color.FromArgb(26, 36, 48);
            else if (control is Button button)
            {
                button.UseVisualStyleBackColor = false; button.FlatStyle = FlatStyle.Flat;
                if (button.BackColor != Color.DarkRed) button.BackColor = Color.FromArgb(29, 54, 68);
            }
            else if (control.GetType().Name != "Canvas") control.BackColor = Color.FromArgb(19, 23, 30);
            if (control is TabPage page) page.UseVisualStyleBackColor = false;
        }
        foreach (System.Windows.Forms.Control child in control.Controls) ApplyTheme(child);
    }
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
