using Nova.Desktop;

internal static class EditorQa
{
    internal static void Run(bool automatic=false)
    {
        Exception? failure=null;
        var thread=new Thread(()=>
        {
            var tempRoot=Path.GetFullPath(Path.GetTempPath());
            var directory=Path.Combine(tempRoot,"nova-editor-qa-"+Guid.NewGuid().ToString("N"));
            try
            {
                Directory.CreateDirectory(directory);
                Application.SetHighDpiMode(HighDpiMode.PerMonitorV2);Application.EnableVisualStyles();
                using var window=new Form{Text="NOVA Editor QA · isolated data",Size=new Size(1200,820),MinimumSize=new Size(1024,760)};
                var editor=new ProfileEditor(Path.Combine(directory,"profiles.db"));window.Controls.Add(editor);
                if(automatic)window.Shown+=(_,_)=>window.BeginInvoke(()=>
                {
                    try
                    {
                        IEnumerable<System.Windows.Forms.Control> Descendants(System.Windows.Forms.Control root)=>root.Controls.Cast<System.Windows.Forms.Control>().SelectMany(c=>new[]{c}.Concat(Descendants(c)));
                        IButtonControl Button(Form form,string text)=>(IButtonControl)Descendants(form).First(c=>c is IButtonControl && c.Text==text);
                        void NextModal(Action<Form> check)=>window.BeginInvoke(()=>
                        {
                            try{check(Application.OpenForms.Cast<Form>().Last(f=>f!=window));}
                            catch(Exception e){failure=e;foreach(var form in Application.OpenForms.Cast<Form>().Where(f=>f!=window).ToArray())form.Close();}
                        });
                        var canvas=Descendants(editor).First(c=>c.GetType().Name=="Canvas");
                        var point=new Point((int)(canvas.Width*.18),(int)(canvas.Height*.19));
                        typeof(System.Windows.Forms.Control).GetMethod("OnMouseDown",System.Reflection.BindingFlags.Instance|System.Reflection.BindingFlags.NonPublic)!.Invoke(canvas,[new MouseEventArgs(MouseButtons.Left,1,point.X,point.Y,0)]);
                        typeof(System.Windows.Forms.Control).GetMethod("OnMouseUp",System.Reflection.BindingFlags.Instance|System.Reflection.BindingFlags.NonPublic)!.Invoke(canvas,[new MouseEventArgs(MouseButtons.Left,1,point.X,point.Y,0)]);
                        NextModal(dialog=>
                        {
                            if(dialog.Text!="Choose a binding")throw new Exception("Binding picker missing");
                            var list=Descendants(dialog).OfType<ListBox>().Single();
                            list.SelectedItem=list.Items.Cast<object>().First(item=>(string?)item.GetType().GetProperty("Action")!.GetValue(item)=="key:32");
                            Button(dialog,"Choose").PerformClick();
                        });
                        Button(window,"Choose binding").PerformClick();
                        if(failure!=null)throw failure;
                        if(Descendants(editor).OfType<TextBox>().Single(c=>c.AccessibleName=="Binding").Text!="key:32")throw new Exception("Binding selection was not returned");
                        NextModal(dialog=>
                        {
                            if(!Descendants(dialog).OfType<Label>().Any(c=>c.Text.Contains("no PC input",StringComparison.OrdinalIgnoreCase)))throw new Exception("Preview safety label missing");
                            dialog.Close();
                        });
                        Button(window,"Preview").PerformClick();
                        if(failure!=null)throw failure;
                        Console.WriteLine("PASS isolated native editor binding selection and read-only preview; user data untouched");
                    }
                    catch(Exception e){failure=e;}
                    finally{window.Close();}
                });
                Application.Run(window);
            }
            catch(Exception e){failure=e;}
            finally
            {
                Microsoft.Data.Sqlite.SqliteConnection.ClearAllPools();
                if(Directory.Exists(directory) && Path.GetDirectoryName(Path.GetFullPath(directory))==tempRoot.TrimEnd(Path.DirectorySeparatorChar))Directory.Delete(directory,true);
            }
        });
        thread.SetApartmentState(ApartmentState.STA);thread.Start();thread.Join();
        if(failure!=null)throw new InvalidOperationException("Editor QA failed",failure);
    }
}
