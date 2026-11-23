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

    public CompanionForm()
    {
        Text = "NOVA · Your Phone. Your Controls. Your Game."; Width = 780; Height = 740; MinimumSize = new Size(760, 720);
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
        panel.Controls.Add(new Label { Text = "1. Connect phone and PC to the same private network", AutoSize = true }); panel.Controls.Add(address);
        panel.Controls.Add(new Label { Text = "2. Copy this certificate fingerprint into the phone", AutoSize = true }); panel.Controls.Add(fingerprint);
        var copy = new Button { Text = "Copy fingerprint", AutoSize = true }; copy.Click += (_, _) => Clipboard.SetText(fingerprint.Text); panel.Controls.Add(copy);
        var pair = new Button { Text = "Generate pairing code (valid 2 minutes)", AutoSize = true };
        pair.Click += (_, _) => { if (host != null) code.Text = host.Pairing.Open(DateTimeOffset.UtcNow); }; panel.Controls.Add(pair); panel.Controls.Add(code);
        panel.Controls.Add(request);
        approve.Click += (_, _) => pending?.TrySetResult(true); decline.Click += (_, _) => pending?.TrySetResult(false);
        var decisions = new FlowLayoutPanel { AutoSize = true }; decisions.Controls.Add(approve); decisions.Controls.Add(decline); panel.Controls.Add(decisions);
        panel.Controls.Add(armed);
        armed.CheckedChanged += (_, _) => { try { host?.Arm(armed.Checked); } catch (Exception e) { Report(e.Message); armed.Checked = false; } };
        var stop = new Button { Text = "EMERGENCY STOP  ·  Ctrl + Alt + F12", AutoSize = true, BackColor = Color.DarkRed, ForeColor = Color.White };
        stop.Click += (_, _) => Stop(); panel.Controls.Add(stop);
        panel.Controls.Add(new Label { Text = "Diagnostic events · starts disarmed · stop before switching games", AutoSize = true }); panel.Controls.Add(log);
        timer.Tick += (_, _) => { armed.Enabled = host?.Connected == true; if (!engine.Armed) armed.Checked = false; if (pending?.Task.IsCompleted == true) { pending = null; approve.Enabled = decline.Enabled = false; request.Text = "No pending phone"; } };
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
            code.Text = host.Pairing.Open(DateTimeOffset.UtcNow);
            if (!RegisterHotKey(Handle, 1, 0x0001 | 0x0002 | 0x4000, 0x7B)) Report("Global stop shortcut unavailable; use the red stop button.");
            timer.Start();
        }
        catch (Exception e) { Report($"Could not start receiver: {e.Message}"); }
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
