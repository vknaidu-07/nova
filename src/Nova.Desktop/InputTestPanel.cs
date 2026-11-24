namespace Nova.Desktop;

public sealed class InputTestPanel : UserControl
{
    public InputTestPanel()
    {
        Dock = DockStyle.Fill; BackColor = NovaDesign.Background; ForeColor = NovaDesign.Text;
        var help = new Label { Dock = DockStyle.Top, Height = 112, Padding = new Padding(16), ForeColor = NovaDesign.Muted, Text = "Input test pad\nEnable real input, click below, then check matching DOWN and UP events.\nUse Stop input before switching apps." };
        var events = new ListBox { Dock = DockStyle.Bottom, Height = 180 };
        var target = new TextBox { Dock = DockStyle.Fill, Multiline = true, Font = NovaDesign.Font(16), Text = "Click here to receive test inputs.", BackColor = NovaDesign.Raised, ForeColor = NovaDesign.Accent };
        void Log(string text) { if (events.Items.Count >= 100) events.Items.RemoveAt(0); events.Items.Add($"{DateTime.Now:HH:mm:ss.fff} {text}"); events.TopIndex = events.Items.Count - 1; }
        target.KeyDown += (_, e) => { Log($"DOWN {e.KeyCode}"); e.SuppressKeyPress = true; };
        target.KeyUp += (_, e) => { Log($"UP {e.KeyCode}"); e.SuppressKeyPress = true; };
        target.MouseDown += (_, e) => Log($"MOUSE DOWN {e.Button}"); target.MouseUp += (_, e) => Log($"MOUSE UP {e.Button}");
        Controls.Add(target); Controls.Add(events); Controls.Add(help);
    }
}
