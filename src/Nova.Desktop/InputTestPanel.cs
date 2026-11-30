using System.Text.RegularExpressions;

namespace Nova.Desktop;

public sealed class InputTestPanel : UserControl
{
    private enum EventKind { Keys, Mouse, System }
    private readonly record struct Entry(string Time, EventKind Kind, string Detail)
    {
        public override string ToString() => $"{Time,-12}  {Kind,-6}  {Detail}";
    }

    private static readonly Regex MouseValues = new(@"\((-?\d+), (-?\d+)\) · held (\d+)$");
    private readonly Label mouseStatus = NovaDesign.Label("Waiting for mouse movement", 13);
    private readonly List<Entry> history = [];
    private readonly ListBox events = new()
    {
        Dock = DockStyle.Fill,
        HorizontalScrollbar = true,
        DrawMode = DrawMode.OwnerDrawFixed,
        ItemHeight = 24,
        AccessibleName = "Input event log"
    };
    private readonly ComboBox filter = new() { DropDownStyle = ComboBoxStyle.DropDownList, Width = 112 };
    private readonly NovaCheckBox follow = new() { Text = "Follow latest", AutoSize = false, Width = 122, Height = 30, Checked = true };
    private readonly Label listening = NovaDesign.Label("Click the test pad to listen", 14, true);
    private readonly HashSet<Keys> heldKeys = [];
    private readonly Label pressedKeys = NovaDesign.Label("", 13, true, NovaDesign.Connected);
    private readonly Label realInput = NovaDesign.Label("Real input off", 14, true);

    public InputTestPanel()
    {
        Dock = DockStyle.Fill;
        var pad = new TextBox
        {
            Dock = DockStyle.Fill, Multiline = true,
            Text = "Focus this pad to receive keyboard and mouse input.",
            AccessibleName = "Keyboard and mouse test pad"
        };
        var padHeader = new FlowLayoutPanel { Dock = DockStyle.Top, Height = 34 };
        padHeader.Controls.Add(listening);
        padHeader.Controls.Add(realInput);
        padHeader.Controls.Add(pressedKeys);
        var padSection = new SurfacePanel { Dock = DockStyle.Fill, Padding = new Padding(12) };
        mouseStatus.Dock = DockStyle.Bottom;
        mouseStatus.AutoSize = false;
        mouseStatus.Height = 24;
        padSection.Controls.Add(pad);
        padSection.Controls.Add(mouseStatus);
        padSection.Controls.Add(padHeader);

        filter.Items.AddRange(["All", "Keys", "Mouse", "System"]);
        filter.SelectedIndex = 0;
        filter.AccessibleName = "Filter input events";
        filter.SelectedIndexChanged += (_, _) => RefreshLog();
        var actions = new FlowLayoutPanel
        {
            Dock = DockStyle.Top, Height = 52, WrapContents = false, Padding = new Padding(0, 4, 0, 0)
        };
        actions.Controls.Add(NovaDesign.Label("Event log", 16, true));
        actions.Controls.Add(filter);
        actions.Controls.Add(follow);
        actions.Controls.Add(NovaDesign.Button("Clear", () => { history.Clear(); events.Items.Clear(); }));
        var logSection = new SurfacePanel { Dock = DockStyle.Fill, Padding = new Padding(12) };
        logSection.Controls.Add(events);
        logSection.Controls.Add(actions);

        var grid = new TableLayoutPanel { Dock = DockStyle.Fill, ColumnCount = 1, RowCount = 2 };
        grid.RowStyles.Add(new RowStyle(SizeType.Percent, 40));
        grid.RowStyles.Add(new RowStyle(SizeType.Percent, 60));
        grid.Controls.Add(padSection, 0, 0);
        grid.Controls.Add(logSection, 0, 1);
        Controls.Add(grid);

        pad.Enter += (_, _) => { listening.Text = "● Listening"; listening.ForeColor = NovaDesign.Connected; };
        pad.Leave += (_, _) =>
        {
            listening.Text = "Click the test pad to listen";
            listening.ForeColor = NovaDesign.Text;
            heldKeys.Clear();
            ShowHeldKeys();
        };
        pad.KeyDown += (_, e) =>
        {
            if (heldKeys.Add(e.KeyCode)) ShowHeldKeys();
            Add(EventKind.Keys, $"DOWN {e.KeyCode}");
            e.SuppressKeyPress = true;
        };
        pad.KeyUp += (_, e) =>
        {
            if (heldKeys.Remove(e.KeyCode)) ShowHeldKeys();
            Add(EventKind.Keys, $"UP {e.KeyCode}");
            e.SuppressKeyPress = true;
        };
        pad.MouseDown += (_, e) => Add(EventKind.Mouse, $"MOUSE DOWN {e.Button}");
        pad.MouseUp += (_, e) => Add(EventKind.Mouse, $"MOUSE UP {e.Button}");
        events.DrawItem += (_, e) =>
        {
            e.DrawBackground();
            if (e.Index < 0 || events.Items[e.Index] is not Entry entry) return;
            var color = (e.State & DrawItemState.Selected) != 0 ? SystemColors.HighlightText :
                entry.Kind switch { EventKind.Keys => NovaDesign.Connected, EventKind.Mouse => NovaDesign.Waiting, _ => NovaDesign.Text };
            TextRenderer.DrawText(e.Graphics, entry.ToString(), events.Font, e.Bounds, color,
                TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix | TextFormatFlags.SingleLine);
            e.DrawFocusRectangle();
        };
        events.MouseWheel += (_, e) => { if (e.Delta > 0) follow.Checked = false; };
        follow.CheckedChanged += (_, _) => ScrollToLatest();
    }

    private void ShowHeldKeys() => pressedKeys.Text = string.Join("  ", heldKeys.Take(6));

    internal void SetArmed(bool armed)
    {
        realInput.Text = armed ? "● Real input on" : "○ Real input off";
        realInput.ForeColor = armed ? NovaDesign.Waiting : NovaDesign.Muted;
    }

    internal void Report(string message)
    {
        var mouse = IsMouseTelemetry(message);
        if (mouse)
        {
            var values = MouseValues.Match(message);
            if (values.Success)
                mouseStatus.Text = $"Last mouse event   ΔX {values.Groups[1]}   ΔY {values.Groups[2]}   Held {values.Groups[3]}";
        }
        Add(mouse ? EventKind.Mouse : EventKind.System, message);
    }

    internal static bool IsMouseTelemetry(string message) =>
        message.StartsWith("LIVE · move ", StringComparison.Ordinal) ||
        message.StartsWith("TEST · move ", StringComparison.Ordinal) ||
        message.StartsWith("LIVE · scroll ", StringComparison.Ordinal) ||
        message.StartsWith("TEST · scroll ", StringComparison.Ordinal);

    internal void StyleLog() => events.Font = new Font(FontFamily.GenericMonospace, 13, GraphicsUnit.Pixel);

    private bool Matches(Entry entry) => filter.SelectedIndex == 0 || filter.SelectedIndex == (int)entry.Kind + 1;

    private void Add(EventKind kind, string detail)
    {
        if (history.Count == 300)
        {
            if (Matches(history[0])) events.Items.RemoveAt(0);
            history.RemoveAt(0);
        }
        var entry = new Entry(DateTime.Now.ToString("HH:mm:ss.fff"), kind, detail);
        history.Add(entry);
        if (!Matches(entry)) return;
        events.Items.Add(entry);
        ScrollToLatest();
    }

    private void RefreshLog()
    {
        events.BeginUpdate();
        try
        {
            events.Items.Clear();
            events.Items.AddRange(history.Where(Matches).Cast<object>().ToArray());
            ScrollToLatest();
        }
        finally { events.EndUpdate(); }
    }

    private void ScrollToLatest()
    {
        if (follow.Checked && events.Items.Count > 0) events.TopIndex = events.Items.Count - 1;
    }
}
