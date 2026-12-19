using System.Diagnostics;
using System.Reflection;
using System.Runtime.InteropServices;
using Nova.Desktop;

internal static class ApprovalQa
{
    internal static void Run(bool automatic,string? snapshotPath=null)
    {
        Exception? failure=null;
        var thread=new Thread(()=>
        {
            try
            {
                Application.SetHighDpiMode(HighDpiMode.PerMonitorV2);Application.EnableVisualStyles();
                typeof(CompanionForm).Assembly.GetType("Nova.Desktop.NovaDesign")!.GetMethod("LoadFonts",BindingFlags.Static|BindingFlags.NonPublic)!.Invoke(null,null);
                using var owner=new Form{Text="NOVA · approval preview · isolated, no receiver",Size=new Size(1040,720),StartPosition=FormStartPosition.Manual,Location=new Point(80,60),BackColor=Color.FromArgb(11,11,12),ForeColor=Color.White};
                owner.Controls.Add(new Label{Text="NOVA approval preview\nNo receiver, phone trust or game input is active here.",AutoSize=true,Location=new Point(40,40),Font=new Font("Segoe UI",18)});
                owner.Shown+=(_,_)=>owner.BeginInvoke(()=>
                {
                    try
                    {
                        if(!automatic)
                        {
                            var demo=NewDecision();
                            _=Task.Delay(TimeSpan.FromSeconds(90)).ContinueWith(_=>demo.TrySetResult(false),TaskScheduler.Default);
                            using var preview=new PhoneApprovalDialog("NOVA test phone",demo,DateTimeOffset.UtcNow.AddSeconds(90));
                            preview.ShowDialog(owner);owner.Close();return;
                        }
                        IEnumerable<Control> Descendants(Control root)=>root.Controls.Cast<Control>().SelectMany(c=>new[]{c}.Concat(Descendants(c)));
                        IButtonControl Button(Form form,string name)=>(IButtonControl)Descendants(form).Single(c=>c.Name==name);
                        void Check(string label,bool accepted,Action<PhoneApprovalDialog,TaskCompletionSource<bool>> exercise)
                        {
                            var decision=NewDecision();
                            using var dialog=new PhoneApprovalDialog("QA phone & tablet\n",decision,DateTimeOffset.UtcNow.AddSeconds(29));
                            using var safety=new System.Windows.Forms.Timer{Interval=4000};
                            safety.Tick+=(_,_)=>{failure??=new Exception("Approval scenario did not finish: "+label);decision.TrySetResult(false);dialog.Close();};
                            dialog.Shown+=(_,_)=>dialog.BeginInvoke(()=>
                            {
                                try
                                {
                                    if(IsWindowEnabled(owner.Handle))throw new Exception("Owner is interactive behind modal");
                                    var ownerCenter=new Point(owner.Left+owner.Width/2,owner.Top+owner.Height/2);
                                    var dialogCenter=new Point(dialog.Left+dialog.Width/2,dialog.Top+dialog.Height/2);
                                    if(Math.Abs(ownerCenter.X-dialogCenter.X)>40 || Math.Abs(ownerCenter.Y-dialogCenter.Y)>40)throw new Exception("Approval is not centered over NOVA");
                                    if(dialog.ShowInTaskbar || dialog.TopMost)throw new Exception("Approval became a global or separate taskbar window");
                                    var approve=Descendants(dialog).Single(c=>c.Name=="approvePhone");
                                    var reject=Descendants(dialog).Single(c=>c.Name=="rejectPhone");
                                    if(!ReferenceEquals(dialog.CancelButton,reject) || !ReferenceEquals(dialog.AcceptButton,reject) || !reject.Focused)throw new Exception("Default focus/Escape must reject");
                                    if(approve.Width<160 || approve.Height<44 || reject.Height<44)throw new Exception("Decision targets are too small");
                                    if(Descendants(dialog).Single(c=>c.Name=="requestedPhoneName").Text!="QA phone & tablet")throw new Exception("Phone display text changed or contains controls");
                                    if(snapshotPath!=null)
                                    {
                                        Directory.CreateDirectory(Path.GetDirectoryName(snapshotPath)!);
                                        using var bitmap=new Bitmap(dialog.Width,dialog.Height);
                                        dialog.DrawToBitmap(bitmap,new Rectangle(Point.Empty,bitmap.Size));
                                        bitmap.Save(snapshotPath,System.Drawing.Imaging.ImageFormat.Png);
                                        snapshotPath=null;
                                    }
                                    exercise(dialog,decision);
                                }
                                catch(Exception e){failure=e;decision.TrySetResult(false);dialog.Close();}
                            });
                            safety.Start();var result=dialog.ShowDialog(owner);safety.Stop();
                            if(failure!=null)throw new Exception(label,failure);
                            if(!decision.Task.IsCompletedSuccessfully || decision.Task.Result!=accepted || (result==DialogResult.Yes)!=accepted)throw new Exception("Incorrect approval decision: "+label);
                            if(!IsWindowEnabled(owner.Handle))throw new Exception("Owner did not regain input");
                            Console.WriteLine("PASS "+label);
                        }
                        Check("Centered explicit approval, readable phone name and safe default focus",true,(dialog,_)=>Button(dialog,"approvePhone").PerformClick());
                        Check("Reject completes false and restores owner",false,(dialog,_)=>Button(dialog,"rejectPhone").PerformClick());
                        Check("Escape cancellation completes false",false,(dialog,_)=>dialog.CancelButton!.PerformClick());
                        Check("Closing the window rejects",false,(dialog,_)=>dialog.Close());
                        Check("Expired request cannot be approved",false,(dialog,decision)=>{decision.TrySetResult(false);Button(dialog,"approvePhone").PerformClick();});
                        var elapsed=Stopwatch.StartNew();
                        Check("External timeout/stop closes the popup without a click",false,(_,decision)=>decision.TrySetResult(false));
                        if(elapsed.Elapsed>TimeSpan.FromSeconds(2))throw new Exception("Completed request left stale approval UI");
                        owner.Close();
                    }
                    catch(Exception e){failure=e;owner.Close();}
                });
                Application.Run(owner);
            }
            catch(Exception e){failure=e;}
        }){IsBackground=true};
        thread.SetApartmentState(ApartmentState.STA);thread.Start();
        if(!thread.Join(TimeSpan.FromSeconds(automatic?30:100)))throw new Exception("Approval UI QA exceeded its deadline");
        if(failure!=null)throw new Exception("Approval UI QA failed",failure);
    }
    private static TaskCompletionSource<bool> NewDecision()=>new(TaskCreationOptions.RunContinuationsAsynchronously);
    [DllImport("user32.dll")]
    [return: MarshalAs(UnmanagedType.Bool)]
    private static extern bool IsWindowEnabled(IntPtr window);
}
