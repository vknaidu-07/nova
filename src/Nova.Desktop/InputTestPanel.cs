namespace Nova.Desktop;

public sealed class InputTestPanel : UserControl
{
    public InputTestPanel()
    {
        Dock = DockStyle.Fill; BackColor = Color.FromArgb(19, 23, 30); ForeColor = Color.White;
        var help = new Label { Dock = DockStyle.Top, Height = 80, Padding = new Padding(16), Text = "INPUT TEST PAD\nConnect your phone, enable real input in Connection, then click the text area below. Tap controller buttons and verify matching DOWN / UP events. Stop before switching to another application." };
        var events = new ListBox { Dock = DockStyle.Bottom, Height = 180 };
        var target = new TextBox { Dock = DockStyle.Fill, Multiline = true, Font = new Font("Consolas", 16), Text = "Click here to receive test inputs.", BackColor = Color.FromArgb(26, 36, 48), ForeColor = Color.Cyan };
        void Log(string text) { if (events.Items.Count >= 100) events.Items.RemoveAt(0); events.Items.Add($"{DateTime.Now:HH:mm:ss.fff} {text}"); events.TopIndex = events.Items.Count - 1; }
        target.KeyDown += (_, e) => { Log($"DOWN {e.KeyCode}"); e.SuppressKeyPress = true; };
        target.KeyUp += (_, e) => { Log($"UP {e.KeyCode}"); e.SuppressKeyPress = true; };
        target.MouseDown += (_, e) => Log($"MOUSE DOWN {e.Button}"); target.MouseUp += (_, e) => Log($"MOUSE UP {e.Button}");
        Controls.Add(target); Controls.Add(events); Controls.Add(help);
    }
}
