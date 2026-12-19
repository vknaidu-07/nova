using Nova.Core;
using Nova.Desktop;
using Control = System.Windows.Forms.Control;

internal static class GamepadSetupQa
{
    internal static void Run()
    {
        Exception? failure=null;
        var thread=new Thread(()=>
        {
            try
            {
                Application.SetHighDpiMode(HighDpiMode.PerMonitorV2);Application.EnableVisualStyles();NovaDesign.LoadFonts();
                var state=new GamepadSetupState(false,false,false,false,false);
                var connectCalls=0;var startCalls=0;var outputCalls=0;var inputCalls=0;var stopCalls=0;
                TaskCompletionSource<bool> startGate=NewGate();
                var actions=new GamepadSetupActions(()=>connectCalls++,async _=>
                {
                    startCalls++;var accepted=await startGate.Task;
                    if(accepted)state=state with{Available=true,Capable=true};return accepted;
                },()=>{stopCalls++;state=state with{Available=false,Capable=false,XboxOutput=false,InputArmed=false};return Task.CompletedTask;},
                output=>{outputCalls++;state=state with{XboxOutput=output==OutputMode.Gamepad,InputArmed=false};},
                value=>{inputCalls++;state=state with{InputArmed=value};});
                using var owner=new Form{Text="NOVA Xbox setup · isolated, no receiver",ClientSize=new Size(1016,760),BackColor=NovaDesign.Background};
                using var page=new GamepadPanel(()=>state,actions){Dock=DockStyle.Fill};owner.Controls.Add(page);
                using var safety=new System.Windows.Forms.Timer{Interval=12000};
                safety.Tick+=(_,_)=>{failure??=new Exception("Xbox setup UI checks timed out");owner.Close();};
                IEnumerable<Control> All(Control root)=>root.Controls.Cast<Control>().SelectMany(c=>new[]{c}.Concat(All(c)));
                T Find<T>(string name) where T:Control=>All(page).OfType<T>().Single(c=>c.Name==name);
                NovaButton Main()=>Find<NovaButton>("xboxSetupAction");
                void Expect(bool value,string message){if(!value)throw new Exception(message);}
                void ActionIs(string text)=>Expect(Main().Text==text,$"Expected action '{text}', got '{Main().Text}'");
                void Set(GamepadSetupState next){state=next;page.RefreshState();}
                void Snapshot(string name)
                {
                    Directory.CreateDirectory("artifacts");using var bitmap=new Bitmap(page.Width,page.Height);
                    page.DrawToBitmap(bitmap,new Rectangle(Point.Empty,bitmap.Size));bitmap.Save(Path.Combine("artifacts",name+".png"),System.Drawing.Imaging.ImageFormat.Png);
                }
                void CheckLayout()
                {
                    var scroll=Find<FlowLayoutPanel>("xboxSetupFlow");
                    Expect(!scroll.HorizontalScroll.Visible,"Setup requires horizontal scrolling: "+string.Join("; ",scroll.Controls.Cast<Control>().Select(c=>$"{c.Name}: {c.Bounds}, visible={c.Visible}")));
                    var button=Main();Expect(button.Width>=160&&button.Height>=44,"Primary target is too small");
                    Expect(button.Parent!.ClientRectangle.Contains(button.Bounds),"Primary action is outside its setup row");
                    Expect(All(page).OfType<NovaButton>().Count(b=>b.Visible&&b.Primary)==1,"Setup should show exactly one primary action");
                    foreach(var step in All(page).OfType<XboxSetupStep>())
                        foreach(var label in step.Controls.OfType<Label>())
                        {
                            Expect(step.ClientRectangle.Contains(label.Bounds),"Step copy escapes its row");
                            if(step==button.Parent)Expect(!label.Bounds.IntersectsWith(button.Bounds),"Step copy overlaps the action");
                            var needed=TextRenderer.MeasureText(label.Text,label.Font,new Size(label.Width,int.MaxValue),TextFormatFlags.WordBreak);
                            Expect(needed.Height<=label.Height,"Setup text is clipped: "+label.Text);
                        }
                }
                owner.Shown+=async(_,_)=>
                {
                    try
                    {
                        safety.Start();await Task.Yield();
                        ActionIs("Connect phone");CheckLayout();
                        Expect(!Find<FlowLayoutPanel>("xboxSetupDetailsContent").Visible,"Details should start collapsed");
                        Expect(startCalls+outputCalls+inputCalls==0,"Rendering triggered gamepad operations");
                        Snapshot("xbox-setup-disconnected");Main().PerformClick();
                        Expect(connectCalls==1&&startCalls==0,"Connect action started Xbox support");
                        Console.WriteLine("PASS Initial view is simple; Connect only navigates; no input or helper activation");

                        Set(state with{Connected=true});ActionIs("Start Xbox mode");Main().PerformClick();
                        Expect(!Main().Enabled&&startCalls==1,"Starting did not lock duplicate actions");Main().PerformClick();
                        startGate.SetResult(false);await Task.Delay(40);ActionIs("Start Xbox mode");
                        Expect(startCalls==1&&!state.Available&&inputCalls==0,"Cancelled permission changed output/input");
                        startGate=NewGate();Main().PerformClick();startGate.SetException(new IOException("Isolated launch failure"));await Task.Delay(40);
                        ActionIs("Start Xbox mode");Expect(Main().Enabled&&Find<Label>("xboxSetupFeedback").Text.Contains("couldn't start",StringComparison.Ordinal)&&inputCalls==0,"Failed start did not offer a safe retry");
                        startGate=NewGate();Main().PerformClick();startGate.SetResult(true);await Task.Delay(40);
                        ActionIs("Use Xbox output");Expect(!state.XboxOutput&&!state.InputArmed&&inputCalls==0,"Starting automatically enabled output or input");
                        Main().PerformClick();ActionIs("Enable input");CheckLayout();
                        Expect(outputCalls==1&&state.XboxOutput&&!state.InputArmed,"Output selection must leave input off");
                        Snapshot("xbox-setup-ready");
                        Main().PerformClick();ActionIs("Pause input");Expect(state.InputArmed&&inputCalls==1,"Explicit Enable did not arm input");
                        Main().PerformClick();ActionIs("Enable input");Expect(!state.InputArmed&&inputCalls==2,"Pause changed more than input");
                        Console.WriteLine("PASS Cancel, busy, start, output choice, explicit enable and pause preserve safe sequencing");

                        Set(state with{Available=false,Capable=false,InputArmed=false,Failure="Isolated helper-loss example"});ActionIs("Start Xbox mode");
                        Expect(startCalls==3&&inputCalls==2,"Helper loss automatically restarted or armed input");
                        Set(state with{Available=true,Capable=false,Failure=null});ActionIs("Reconnect phone");Main().PerformClick();
                        Expect(connectCalls==2&&inputCalls==2,"Unsupported phone activated input");
                        Set(state with{Connected=false,Capable=false});ActionIs("Connect phone");
                        Console.WriteLine("PASS Disconnection, unavailable helper and incompatible phone show the correct next step");

                        Set(new(true,true,true,true,false));Find<NovaButton>("xboxSetupDetails").PerformClick();
                        Expect(Find<FlowLayoutPanel>("xboxSetupDetailsContent").Visible&&Find<NovaButton>("stopXboxMode").Visible,"Details or stop action is inaccessible");
                        Find<FlowLayoutPanel>("xboxSetupFlow").ScrollControlIntoView(Find<FlowLayoutPanel>("xboxSetupDetailsContent"));
                        Snapshot("xbox-setup-details");
                        Find<ComboBox>("xboxOutputMode").SelectedIndex=0;ActionIs("Use Xbox output");
                        Expect(!state.InputArmed&&!state.XboxOutput&&outputCalls==2,"Advanced output choice changed safety behavior");
                        Find<NovaButton>("stopXboxMode").PerformClick();await Task.Yield();ActionIs("Start Xbox mode");
                        Expect(stopCalls==1&&!state.Available&&!state.InputArmed&&!state.XboxOutput,"Stopping did not return to neutral keyboard/mouse state");
                        Find<NovaButton>("xboxSetupDetails").PerformClick();
                        owner.ClientSize=new Size(680,700);Set(new(false,false,false,false,false));await Task.Yield();CheckLayout();
                        Snapshot("xbox-setup-narrow");
                        Expect(!All(page).OfType<XboxControllerIllustration>().Single().Visible,"Illustration should give way to controls in a narrow window");
                        Set(new(true,true,true,true,false));CheckLayout();
                        Console.WriteLine("PASS Details, output selection, stopping and narrow-window controls remain usable");
                        owner.Close();
                    }
                    catch(Exception e){failure=e;owner.Close();}
                };
                Application.Run(owner);
            }
            catch(Exception e){failure=e;}
        }){IsBackground=true};
        thread.SetApartmentState(ApartmentState.STA);thread.Start();
        if(!thread.Join(TimeSpan.FromSeconds(25)))throw new Exception("Xbox setup UI QA exceeded its deadline");
        if(failure!=null)throw new Exception("Xbox setup UI QA failed",failure);
    }
    private static TaskCompletionSource<bool> NewGate()=>new(TaskCreationOptions.RunContinuationsAsynchronously);
}
