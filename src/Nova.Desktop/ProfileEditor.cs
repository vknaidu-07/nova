using System.Drawing.Drawing2D;
using Nova.Core;
using Nova.Storage;
using Control = Nova.Core.Control;

namespace Nova.Desktop;

public sealed class ProfileEditor : UserControl
{
    private readonly ProfileStore store;
    private Profile profile = Profile.Default;
    private readonly ComboBox profiles = new() { DropDownStyle = ComboBoxStyle.DropDownList, Width = 200 };
    private readonly ComboBox layers = new() { DropDownStyle = ComboBoxStyle.DropDownList, Width = 120 };
    private readonly Canvas surface = new() { Dock = DockStyle.Fill, BackColor = NovaDesign.Background };
    private readonly TextBox name = new() { Width = 220 };
    private readonly TextBox executable = new() { Width = 220 };
    private readonly TextBox label = new() { Width = 220 };
    private readonly TextBox action = new() { Width = 220 };
    private readonly ComboBox kind = new() { DropDownStyle = ComboBoxStyle.DropDownList, Width = 220 };
    private readonly ComboBox snapGrid = new() { DropDownStyle = ComboBoxStyle.DropDownList, Width = 110 };
    private readonly NovaCheckBox alignGuides = new() {Text="Alignment guides",Checked=true,AutoSize=true};
    private IReadOnlyList<EditorGuide> guideLines=[];
    private readonly ComboBox shape = new() { DropDownStyle = ComboBoxStyle.DropDownList, Width = 220 };
    private readonly Label pending = NovaDesign.Label("Changes ready to apply", 12);
    private readonly Label selectionHint = NovaDesign.Label("Select a button to edit", 14, true);
    private readonly FlowLayoutPanel buttonFields = new() { AutoSize = true, FlowDirection = FlowDirection.TopDown, WrapContents = false };
    private ToolStripMenuItem undoItem = null!, redoItem = null!;
    private readonly Label status = new() { AutoSize = true };
    private readonly Dictionary<string, NumericUpDown> numbers = [];
    private readonly Stack<Profile> undo = new(), redo = new();
    private List<Profile> saved = [];
    private string? selected;
    private bool loading;
    private PointF? offset;
    private string? hovered;
    private int LayerIndex => Math.Max(0, layers.SelectedIndex);
    private Layer Current => profile.Layers[LayerIndex];
    [System.ComponentModel.DesignerSerializationVisibility(System.ComponentModel.DesignerSerializationVisibility.Hidden)]
    public Func<Profile, Task>? SendToPhone { get; set; }
    [System.ComponentModel.DesignerSerializationVisibility(System.ComponentModel.DesignerSerializationVisibility.Hidden)]
    public Action? BeforeChange { get; set; }

    public ProfileEditor(string? databasePath=null)
    {
        store=new ProfileStore(databasePath);
        Dock = DockStyle.Fill; BackColor = NovaDesign.Background; ForeColor = NovaDesign.Text;
        var top = new FlowLayoutPanel { Dock = DockStyle.Top, AutoSize = true, AutoSizeMode = AutoSizeMode.GrowAndShrink, WrapContents = true, Padding = new Padding(6) };
        top.Controls.Add(profiles); top.Controls.Add(layers);
        var fileMenu = new ContextMenuStrip();
        var editMenu = new ContextMenuStrip();
        var buttonMenu = new ContextMenuStrip();
        foreach (var (title, menu) in new[] { ("File", fileMenu), ("History", editMenu), ("Button", buttonMenu) })
        {
            menu.BackColor = NovaDesign.Raised;
            menu.ForeColor = NovaDesign.Text;
            var trigger = new NovaButton { Text = title + " ▾", AutoSize = true, ContextMenuStrip = menu };
            trigger.Click += (_, _) => menu.Show(trigger, new Point(0, trigger.Height));
            top.Controls.Add(trigger);
        }
        ToolStripMenuItem Button(string title, Action click)
        {
            var menu = title switch
            {
                "Undo" or "Redo" => editMenu,
                "Add" or "Copy button" or "Delete button…" or "Align left" or "Center horizontally" or "Align right" or "Align top" or "Center vertically" or "Align bottom" => buttonMenu,
                _ => fileMenu
            };
            var item = new ToolStripMenuItem(title);
            item.Click += (_, _) => Safe(click);
            menu.Items.Add(item);
            return item;
        }
        Button("Save", () => { profile = profile with { Name = name.Text, Executable = executable.Text }; store.Save(profile.Validate()); Reload(profile.Id); status.Text = "Saved locally"; });
        Button("DualSense-style", () => {
            using var stream = typeof(ProfileEditor).Assembly.GetManifestResourceStream("Nova.DualSensePreset")!;
            using var reader = new StreamReader(stream);
            var preset = ProfileJson.Decode(reader.ReadToEnd()) with { Id = Guid.NewGuid().ToString() };
            store.Save(preset); Reload(preset.Id);
        });
        Button("New", () => LoadProfile(Profile.Default with { Id = Guid.NewGuid().ToString(), Name = "New profile" }));
        Button("Duplicate", () => { var p = profile with { Id = Guid.NewGuid().ToString(), Name = (profile.Name + " copy")[..Math.Min(80, profile.Name.Length + 5)] }; store.Save(p); Reload(p.Id); });
        Button("Delete layout…", () =>
        {
            if (saved.Count <= 1) throw new InvalidOperationException("Keep at least one profile");
            if (!ConfirmDelete($"Delete {profile.Name}?")) return;
            store.Delete(profile.Id);
            Reload();
        }).ForeColor = NovaDesign.Danger;
        Button("Import", () =>
        {
            using var dialog = new OpenFileDialog { Filter = "NOVA profile|*.json" }; if (dialog.ShowDialog() != DialogResult.OK) return;
            if (new FileInfo(dialog.FileName).Length > 262144) throw new FormatException("Profile too large");
            var p = ProfileJson.Decode(File.ReadAllText(dialog.FileName)) with { Id = Guid.NewGuid().ToString() }; store.Save(p); Reload(p.Id);
        });
        Button("Export", () => { using var dialog = new SaveFileDialog { Filter = "NOVA profile|*.json", FileName = "layout.nova.json" }; if (dialog.ShowDialog() == DialogResult.OK) File.WriteAllText(dialog.FileName, ProfileJson.Encode(profile)); });
        undoItem = Button("Undo", () => { if (undo.TryPop(out var p)) { redo.Push(profile); Replace(p, false); } });
        redoItem = Button("Redo", () => { if (redo.TryPop(out var p)) { undo.Push(profile); Replace(p, false); } });
        Button("Add", () => { var c = new Control(Guid.NewGuid().ToString(), "NEW", "key:32", .4f, .4f); ChangeLayer(Current with { Controls = Current.Controls.Append(c).ToArray() }); selected = c.Id; ShowSelected(); });
        Button("Copy button", () => { var c = Current.Controls.FirstOrDefault(c => c.Id == selected); if (c != null) { var copy = c with { Id = Guid.NewGuid().ToString() }; ChangeLayer(Current with { Controls = Current.Controls.Append(copy).ToArray() }); selected = copy.Id; ShowSelected(); } });
        Button("Delete button…", () =>
        {
            var control = Current.Controls.FirstOrDefault(c => c.Id == selected);
            if (Current.Controls.Count <= 1 || control == null || !ConfirmDelete($"Delete {control.Label}?")) return;
            ChangeLayer(Current with { Controls = Current.Controls.Where(c => c.Id != control.Id).ToArray() });
            selected = null;
            ShowSelected();
        }).ForeColor = NovaDesign.Danger;
        foreach(var (title,horizontal,vertical) in new (string,int?,int?)[]{("Align left",-1,null),("Center horizontally",0,null),("Align right",1,null),("Align top",null,-1),("Center vertically",null,0),("Align bottom",null,1)})
            Button(title,()=>{var control=Current.Controls.FirstOrDefault(c=>c.Id==selected);if(control!=null)ChangeControl(EditorGeometry.Align(control,horizontal,vertical));});
        var preview=NovaDesign.Button("Preview",()=>{
            BeforeChange?.Invoke();
            using var dialog=new Form{Text=profile.Name+" · Preview only",Size=new Size(1040,620),MinimumSize=new Size(640,400),StartPosition=FormStartPosition.CenterParent,BackColor=NovaDesign.Background};
            dialog.Controls.Add(new LayoutPreview(profile){Dock=DockStyle.Fill});
            dialog.Controls.Add(new Label{Text="Preview only · no PC input is sent",Dock=DockStyle.Bottom,Height=48,ForeColor=NovaDesign.Muted,TextAlign=ContentAlignment.MiddleCenter});
            dialog.ShowDialog(FindForm());
        });top.Controls.Add(preview);
        snapGrid.Items.AddRange(["Grid off","Coarse grid","Fine grid"]);snapGrid.SelectedIndex=2;snapGrid.SelectedIndexChanged+=(_,_)=>surface.Invalidate();
        alignGuides.CheckedChanged+=(_,_)=>{guideLines=[];surface.Invalidate();};top.Controls.Add(snapGrid);top.Controls.Add(alignGuides);
        var push = new NovaButton { Text = "Send layout to phone", Primary = true, AutoSize = true }; push.Click += async (_, _) => { try { if (SendToPhone == null) throw new InvalidOperationException("Connect a phone first"); await SendToPhone(profile.Validate()); status.Text = "Layout sent to phone"; } catch (Exception e) { status.Text = e.Message; } }; top.Controls.Add(push);
        var inspector = new FlowLayoutPanel { Dock = DockStyle.Right, Width = 250, FlowDirection = FlowDirection.TopDown, WrapContents = false, AutoScroll = true, Padding = new Padding(10) };
        var section = inspector;
        void Field(string text, System.Windows.Forms.Control control)
        {
            control.AccessibleName = text;
            section.Controls.Add(NovaDesign.Label(text, 13));
            section.Controls.Add(control);
        }
        Field("Profile name", name); Field("Game executable path (optional)", executable);
        inspector.Controls.Add(selectionHint);
        inspector.Controls.Add(buttonFields);
        section = buttonFields;
        Field("Button label", label); Field("Binding", action);
        action.PlaceholderText = "key:87 or mouse:left";
        buttonFields.Controls.Add(NovaDesign.Button("Choose binding",()=>{
            using var picker=new BindingPicker(action.Text);if(picker.ShowDialog(FindForm())==DialogResult.OK && picker.ChosenAction is string binding)action.Text=binding;
        }));
        kind.Items.AddRange(["button","moveStick","lookStick","trackpad"]);kind.SelectedIndex=0;Field("Control type",kind);
        shape.Items.AddRange(["rounded", "circle"]); shape.SelectedIndex = 0; Field("Button shape", shape);
        foreach (var key in new[] { "X", "Y", "W", "H", "Opacity" })
        {
            var n = new NumericUpDown { DecimalPlaces = 3, Minimum = 0, Maximum = 1, Increment = .025m, Width = 180 }; numbers[key] = n; Field(key, n);
        }
        var apply = new NovaButton { Text = "Apply button properties", AutoSize = true }; apply.Click += (_, _) => Safe(() =>
        {
            var c = Current.Controls.FirstOrDefault(c => c.Id == selected); if (c == null) return;
            ChangeControl(c with { Label = label.Text, Action = action.Text, X = (float)numbers["X"].Value, Y = (float)numbers["Y"].Value, W = (float)numbers["W"].Value, H = (float)numbers["H"].Value, Opacity = (float)numbers["Opacity"].Value, Shape = shape.SelectedItem?.ToString() ?? "rounded", Kind=kind.SelectedItem?.ToString() ?? "button" });
        });
        buttonFields.Controls.Add(apply);
        buttonFields.Controls.Add(pending);
        label.TextChanged += (_, _) => UpdatePending();
        action.TextChanged += (_, _) => UpdatePending();
        shape.SelectedIndexChanged += (_, _) => UpdatePending();
        kind.SelectedIndexChanged += (_, _) => UpdatePending();
        foreach (var number in numbers.Values)
        {
            number.ValueChanged += (_, _) => UpdatePending();
            number.TextChanged += (_, _) => UpdatePending();
        }
        inspector.Controls.Add(new Label { Text = "Drag buttons on the canvas. Coordinates use fractions of screen size. Exported layouts work in both editors.", Width = 205, Height = 96 });
        var bottom = new Panel { Dock = DockStyle.Bottom, Height = 32 }; status.Dock = DockStyle.Fill; bottom.Controls.Add(status);
        var deviceFrame = new Panel { Dock = DockStyle.Fill, BackColor = NovaDesign.Surface };
        surface.Dock = DockStyle.None;
        deviceFrame.Controls.Add(surface);
        deviceFrame.Resize += (_, _) =>
        {
            var width = Math.Max(0, Math.Min(deviceFrame.ClientSize.Width - 24, (int)((deviceFrame.ClientSize.Height - 24) * 2.2)));
            var height = (int)(width / 2.2);
            surface.SetBounds((deviceFrame.Width - width) / 2, (deviceFrame.Height - height) / 2, width, height);
            surface.Invalidate();
        };
        Controls.Add(deviceFrame); Controls.Add(inspector); Controls.Add(top); Controls.Add(bottom);
        profiles.SelectedIndexChanged += (_, _) => { if (!loading && profiles.SelectedIndex >= 0) LoadProfile(saved[profiles.SelectedIndex]); };
        layers.SelectedIndexChanged += (_, _) => { if (!loading) { BeforeChange?.Invoke(); selected = null; ShowSelected(); surface.Invalidate(); } };
        surface.Paint += (_, e) => Draw(e.Graphics);
        surface.MouseDown += (_, e) =>
        {
            selected = Current.Controls.LastOrDefault(c => ControlBounds(c).Contains(e.Location))?.Id; ShowSelected(); surface.Invalidate();
            var c = Current.Controls.FirstOrDefault(c => c.Id == selected); if (c != null) { undo.Push(profile); redo.Clear(); UpdateHistory(); offset = new PointF(e.X / (float)surface.Width - c.X, e.Y / (float)surface.Height - c.Y); surface.Capture = true; BeforeChange?.Invoke(); }
        };
        surface.MouseLeave += (_, _) => { hovered = null; surface.Invalidate(); };
        surface.MouseMove += (_, e) =>
        {
            var hit = Current.Controls.LastOrDefault(c => ControlBounds(c).Contains(e.Location))?.Id;
            if (hit != hovered)
            {
                hovered = hit;
                surface.Invalidate();
            }
            if (offset is not { } delta || selected == null || surface.Width<=0 || surface.Height<=0) return;
            var c = Current.Controls.First(x => x.Id == selected);
            var (columns,rows)=snapGrid.SelectedIndex switch{0=>(0,0),1=>(20,10),_=>(40,20)};
            var placement=EditorGeometry.Place(c,e.X/(float)surface.Width-delta.X,e.Y/(float)surface.Height-delta.Y,Current.Controls,columns,rows,alignGuides.Checked,Math.Min(.1f,6f/surface.Width),Math.Min(.1f,6f/surface.Height));
            guideLines=placement.Guides;ChangeControl(c with { X = placement.X, Y = placement.Y }, false); ShowSelected();
        };
        surface.MouseUp += (_, _) => { offset = null; surface.Capture = false;guideLines=[];surface.Invalidate(); };
        surface.MouseCaptureChanged += (_, _) => { if (!surface.Capture){offset = null;guideLines=[];surface.Invalidate();} };
        Resize += (_, _) => surface.Invalidate(); Reload();
    }
    public Profile InstallPreset(Profile downloaded)
    {
        BeforeChange?.Invoke();var local=downloaded with{Id=Guid.NewGuid().ToString("N")};store.Save(local.Validate());Reload(local.Id);return local;
    }
    private void Reload(string? id = null)
    {
        saved = store.List(); if (saved.Count == 0) { store.Save(Profile.Default); saved = store.List(); }
        loading = true; profiles.Items.Clear(); profiles.Items.AddRange(saved.Select(p => p.Name).Cast<object>().ToArray());
        profiles.SelectedIndex = Math.Max(0, saved.FindIndex(p => p.Id == id)); loading = false; LoadProfile(saved[profiles.SelectedIndex]);
    }
    private void LoadProfile(Profile p)
    {
        BeforeChange?.Invoke(); profile = p; undo.Clear(); redo.Clear(); selected = null;
        loading = true; name.Text = p.Name; executable.Text = p.Executable; layers.Items.Clear(); layers.Items.AddRange(p.Layers.Select(l => l.Name).Cast<object>().ToArray()); layers.SelectedIndex = 0; loading = false; ShowSelected(); surface.Invalidate();
    }
    private void Replace(Profile p, bool remember = true)
    {
        p.Validate(); BeforeChange?.Invoke(); if (remember) { undo.Push(profile); redo.Clear(); }
        profile = p; name.Text = p.Name; executable.Text = p.Executable; ShowSelected(); surface.Invalidate();
    }
    private void ChangeLayer(Layer l, bool remember = true) => Replace(profile with { Layers = profile.Layers.Select((old, i) => i == LayerIndex ? l : old).ToArray() }, remember);
    private void ChangeControl(Control c, bool remember = true) => ChangeLayer(Current with { Controls = Current.Controls.Select(old => old.Id == c.Id ? c : old).ToArray() }, remember);
    private void UpdateHistory()
    {
        undoItem.Enabled = undo.Count > 0;
        redoItem.Enabled = redo.Count > 0;
    }
    private void ShowSelected()
    {
        UpdateHistory();
        var c = Current.Controls.FirstOrDefault(c => c.Id == selected);
        buttonFields.Visible = c != null;
        selectionHint.Visible = c == null;
        if (c == null) return;
        label.Text = c.Label; action.Text = c.Action; shape.SelectedItem = c.Shape;kind.SelectedItem=c.Kind;
        var values = new[] { c.X, c.Y, c.W, c.H, c.Opacity }; var i = 0; foreach (var n in numbers.Values) n.Value = (decimal)values[i++];
        UpdatePending();
    }
    private bool ConfirmDelete(string question) =>
        MessageBox.Show(this, question, "NOVA Layouts", MessageBoxButtons.YesNo,
            MessageBoxIcon.Warning, MessageBoxDefaultButton.Button2) == DialogResult.Yes;

    private void UpdatePending()
    {
        var control = Current.Controls.FirstOrDefault(c => c.Id == selected);
        if (control == null) { pending.Visible = false; return; }
        var values = new[] { control.X, control.Y, control.W, control.H, control.Opacity };
        pending.Visible = label.Text != control.Label || action.Text != control.Action ||
            shape.SelectedItem?.ToString() != control.Shape || kind.SelectedItem?.ToString()!=control.Kind ||
            numbers.Values.Select((number, index) =>
                !decimal.TryParse(number.Text, out var value) ||
                decimal.Round(value, 3) != decimal.Round((decimal)values[index], 3)).Any(changed => changed);
    }

    private RectangleF ControlBounds(Control c) => new(c.X * surface.Width, c.Y * surface.Height, c.W * surface.Width, c.H * surface.Height);
    private void Draw(Graphics g)
    {
        g.SmoothingMode = SmoothingMode.AntiAlias; using var grid = new Pen(NovaDesign.Raised);
        var (columns,rows)=snapGrid.SelectedIndex switch{0=>(0,0),1=>(20,10),_=>(40,20)};
        for (var i = 1; i < columns; i++)g.DrawLine(grid,surface.Width*i/(float)columns,0,surface.Width*i/(float)columns,surface.Height);
        for (var i = 1; i < rows; i++)g.DrawLine(grid,0,surface.Height*i/(float)rows,surface.Width,surface.Height*i/(float)rows);
        foreach (var c in Current.Controls.OrderBy(c => c.Id == selected))
        {
            var rect = ControlBounds(c); using var brush = new SolidBrush(Color.FromArgb((int)(c.Opacity * 255), NovaDesign.Raised)); if (c.Shape == "circle") g.FillEllipse(brush, CircleBounds(rect)); else g.FillRectangle(brush, rect);
            using var pen = new Pen(c.Id == selected ? NovaDesign.Accent : c.Id == hovered ? NovaDesign.Outline : NovaDesign.Border, c.Id == selected ? 3 : 1); if (c.Shape == "circle") g.DrawEllipse(pen, CircleBounds(rect)); else g.DrawRectangle(pen, rect.X, rect.Y, rect.Width, rect.Height);
            using var format = new StringFormat { Alignment = StringAlignment.Center, LineAlignment = StringAlignment.Center }; using var textBrush = new SolidBrush(NovaDesign.Text); g.DrawString(c.Label, Font, textBrush, rect, format);
        }
        using var guidePen=new Pen(NovaDesign.Connected,1){DashStyle=DashStyle.Dash};
        foreach(var guide in guideLines)if(guide.Vertical)g.DrawLine(guidePen,guide.Position*surface.Width,0,guide.Position*surface.Width,surface.Height);else g.DrawLine(guidePen,0,guide.Position*surface.Height,surface.Width,guide.Position*surface.Height);
    }
    private static RectangleF CircleBounds(RectangleF r) { var d = Math.Min(r.Width, r.Height); return new(r.X + (r.Width-d)/2, r.Y + (r.Height-d)/2, d, d); }
    private void Safe(Action action) { try { action(); } catch (Exception e) { status.Text = e.Message; } }
    protected override void Dispose(bool disposing) { if (disposing) store.Dispose(); base.Dispose(disposing); }
    private sealed class Canvas : Panel { public Canvas() { DoubleBuffered = true; } }
}
