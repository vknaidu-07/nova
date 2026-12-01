using Nova.Core;

namespace Nova.Desktop;

internal sealed class PresetBrowser : UserControl
{
    private readonly PresetCatalogClient client=new(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"NOVA","cache","presets"));
    private readonly CancellationTokenSource lifetime=new();
    private readonly Func<Profile,Profile> install;
    private readonly Action beforePreview;
    private readonly int currentCode;
    private readonly FlowLayoutPanel cards=new(){Dock=DockStyle.Fill,AutoScroll=true,WrapContents=true,Padding=new Padding(8)};
    private readonly Label message=NovaDesign.Label("Optional layouts download only when requested.",14,false,NovaDesign.Muted);
    private bool loaded,loading,opening;
    internal PresetBrowser(Func<Profile,Profile> install,Action beforePreview,int currentCode)
    {
        this.install=install;this.beforePreview=beforePreview;this.currentCode=currentCode;
        var heading=new FlowLayoutPanel{Dock=DockStyle.Top,AutoSize=true,FlowDirection=FlowDirection.TopDown,Padding=new Padding(8)};
        heading.Controls.Add(NovaDesign.Label("Find your setup",30,true));heading.Controls.Add(message);
        var refresh=NovaDesign.Button("Refresh catalog",()=>_ = LoadCatalog());heading.Controls.Add(refresh);
        Controls.Add(cards);Controls.Add(heading);
    }
    internal Task EnsureLoadedAsync()=>loaded?Task.CompletedTask:LoadCatalog();
    private async Task LoadCatalog()
    {
        if(loading||IsDisposed)return;loading=true;message.Text="Loading optional presets…";
        try
        {
            var entries=await client.CatalogAsync(lifetime.Token);if(IsDisposed)return;
            Render(entries);loaded=true;message.Text="Verified downloads · installs preserve your existing layouts.";
        }
        catch(OperationCanceledException){}
        catch(Exception)
        {
            if(IsDisposed)return;
            var cached=client.CachedCatalog();if(cached!=null){Render(cached);loaded=true;}
            message.Text=cached==null?"Connect to the internet to browse presets. Saved layouts still work offline.":"Offline · showing the saved catalog. Previously previewed layouts may be available.";
        }
        finally{loading=false;}
    }
    private void Render(IReadOnlyList<PresetEntry> entries)
    {
        foreach(System.Windows.Forms.Control card in cards.Controls.Cast<System.Windows.Forms.Control>().ToArray())card.Dispose();cards.Controls.Clear();
        foreach(var entry in entries)
        {
            var card=new SurfacePanel{Width=340,Height=276,Margin=new Padding(0,0,16,16),Padding=new Padding(20)};
            var flow=new FlowLayoutPanel{Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false};
            flow.Controls.Add(NovaDesign.Label(entry.Title,22,true));
            flow.Controls.Add(new Label{Text=entry.Description,Width=292,Height=94,ForeColor=NovaDesign.Muted,Font=NovaDesign.Font(14)});
            flow.Controls.Add(NovaDesign.Label($"Keyboard + mouse · {Math.Max(1,entry.Bytes/1024)} KB",12,false,NovaDesign.Muted));
            var preview=NovaDesign.Button("Preview & install",()=>_ = Preview(entry),true);preview.Enabled=entry.MinAppCode<=currentCode;if(!preview.Enabled)preview.Text="App update required";flow.Controls.Add(preview);card.Controls.Add(flow);cards.Controls.Add(card);
        }
    }
    private async Task Preview(PresetEntry entry)
    {
        if(opening||IsDisposed)return;opening=true;message.Text="Downloading and verifying the preset…";
        try
        {
            var profile=await client.ProfileAsync(entry,lifetime.Token);if(IsDisposed)return;beforePreview();
            using var dialog=new Form{Text=entry.Title+" · Preset preview",Size=new Size(1024,640),MinimumSize=new Size(680,460),StartPosition=FormStartPosition.CenterParent,BackColor=NovaDesign.Background,ForeColor=NovaDesign.Text};
            dialog.Controls.Add(new LayoutPreview(profile){Dock=DockStyle.Fill});
            var actions=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=72,Padding=new Padding(16),FlowDirection=FlowDirection.RightToLeft};
            actions.Controls.Add(NovaDesign.Button("Install new copy",()=>{
                try{install(profile with{Name=entry.Title});message.Text="Installed in Layouts as a new editable copy.";dialog.Close();}
                catch(Exception){message.Text="Could not save this preset. Your existing layouts remain saved.";dialog.Close();}
            },true));
            actions.Controls.Add(NovaDesign.Button("Cancel",dialog.Close));dialog.Controls.Add(actions);
            dialog.Controls.Add(new Label{Text="Preview only · keyboard/mouse bindings. Installation creates a new copy without replacing your controls.",Dock=DockStyle.Top,Height=64,Padding=new Padding(20),ForeColor=NovaDesign.Muted});
            message.Text="Preset verified. Review before installing.";dialog.ShowDialog(FindForm());
        }
        catch(OperationCanceledException){}
        catch(Exception){if(!IsDisposed)message.Text="Could not download or verify this preset. Refresh the catalog and try again.";}
        finally{opening=false;}
    }
    protected override void Dispose(bool disposing){if(disposing){lifetime.Cancel();client.Dispose();lifetime.Dispose();}base.Dispose(disposing);}
}
