namespace Nova.Desktop;

/** Native icons are rendered from website/public/logo.svg by sync-branding.mjs. */
internal static class NovaBrand
{
    internal static Icon CreateIcon()
    {
        using var stream = typeof(NovaBrand).Assembly.GetManifestResourceStream("Nova.AppIcon")
            ?? throw new InvalidOperationException("NOVA application icon is missing");
        using var source = new Icon(stream);
        return (Icon)source.Clone();
    }

    internal static Control Header(int iconSize, int fontSize)
    {
        using var stream = typeof(NovaBrand).Assembly.GetManifestResourceStream("Nova.BrandLogo")
            ?? throw new InvalidOperationException("NOVA logo is missing");
        using var source = Image.FromStream(stream);
        var logo = new PictureBox
        {
            Image = new Bitmap(source), Size = new Size(iconSize, iconSize),
            SizeMode = PictureBoxSizeMode.Zoom, Margin = new Padding(0, 0, 8, 0),
            AccessibleName = "NOVA controller logo", AccessibleRole = AccessibleRole.Graphic
        };
        logo.Disposed += (_, _) => logo.Image?.Dispose();
        var header = new FlowLayoutPanel
        {
            Width = 176, Height = iconSize + 4, WrapContents = false,
            BackColor = Color.Transparent, Margin = new Padding(0, 0, 0, 12)
        };
        var name = NovaDesign.Label("NOVA", fontSize, true);
        name.Margin = new Padding(0, Math.Max(0, (iconSize - fontSize) / 2 - 2), 0, 0);
        header.Controls.Add(logo); header.Controls.Add(name);
        return header;
    }
}
