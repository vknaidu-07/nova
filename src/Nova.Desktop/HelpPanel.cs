using Nova.Core;

namespace Nova.Desktop;

public sealed class HelpPanel : UserControl
{
    public HelpPanel(Func<DiagnosticSummary> snapshot)
    {
        var flow=new FlowLayoutPanel {Dock=DockStyle.Fill,FlowDirection=FlowDirection.TopDown,WrapContents=false,AutoScroll=true,Padding=new Padding(20)};
        Controls.Add(flow);
        flow.Controls.Add(NovaDesign.Label("Ready for your next session",28,true));
        void Paragraph(string text){var label=NovaDesign.Label(text,14,false,NovaDesign.Muted);label.MaximumSize=new Size(680,0);label.Margin=new Padding(0,12,0,12);flow.Controls.Add(label);}
        Paragraph("Reconnect: keep both apps open on the same local network. A remembered phone can reconnect without a new QR. Input always starts off. After PC STOP, choose Allow reconnect before retrying on the phone.");
        Paragraph("Input: click the game after enabling input. Check its own mouse settings if look is too fast or slow. Keyboard/mouse layouts do not create a native console controller. Cloud games and games that restrict injected input can behave differently.");
        Paragraph("Privacy: control traffic stays between your phone and PC over pinned TLS. Optional preset and update requests contact NOVA's website. Diagnostics are saved only when you choose; they contain no addresses, credentials, layout contents or input events.");
        Paragraph("Xbox support is optional and experimental. Starting it asks for administrator approval and can install or update HIDMaestro drivers and a machine-local signing certificate. Normal keyboard/mouse output needs no gamepad driver. Game compatibility varies.");
        flow.Controls.Add(NovaDesign.Button("Review diagnostics",()=>{
            var json=snapshot().ToJson();
            using var dialog=new Form {Text="NOVA · Review diagnostics",Width=720,Height=600,StartPosition=FormStartPosition.CenterParent,BackColor=NovaDesign.Background,ForeColor=NovaDesign.Text,MinimizeBox=false,MaximizeBox=false};
            var preview=new TextBox {Text=json,Multiline=true,ReadOnly=true,Dock=DockStyle.Fill,ScrollBars=ScrollBars.Both,Font=new Font(FontFamily.GenericMonospace,11),BackColor=NovaDesign.Surface,ForeColor=NovaDesign.Text};
            var footer=new FlowLayoutPanel{Dock=DockStyle.Bottom,Height=72,FlowDirection=FlowDirection.RightToLeft,Padding=new Padding(12)};
            footer.Controls.Add(NovaDesign.Button("Close",()=>dialog.Close()));
            footer.Controls.Add(NovaDesign.Button("Save file",()=>{
                using var save=new SaveFileDialog {Title="Save NOVA diagnostics",FileName="NOVA-diagnostics.json",Filter="JSON report (*.json)|*.json",DefaultExt="json",AddExtension=true};
                if(save.ShowDialog(dialog)!=DialogResult.OK)return;
                try{File.WriteAllText(save.FileName,json,new System.Text.UTF8Encoding(false));}
                catch(Exception e) when(e is IOException or UnauthorizedAccessException){MessageBox.Show(dialog,"Could not save the report. Choose a writable folder.","NOVA diagnostics");}
            },true));
            dialog.Controls.Add(preview);dialog.Controls.Add(footer);dialog.ShowDialog(this);
        },true));
        flow.Controls.Add(NovaDesign.Button("Setup, privacy & compatibility",()=>System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo("https://nova-vknaidu-07s-projects.vercel.app/help.html"){UseShellExecute=true})));
    }
}
