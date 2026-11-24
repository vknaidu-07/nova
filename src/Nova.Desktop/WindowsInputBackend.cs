using System.ComponentModel;
using System.Runtime.InteropServices;
using Nova.Core;

namespace Nova.Desktop;

public sealed class WindowsInputBackend : IInputBackend
{
    public void Set(string action, bool down)
    {
        if (action.StartsWith("key:", StringComparison.Ordinal))
        {
            var key = ushort.Parse(action.AsSpan(4));
            var scan = MapVirtualKey(key, 0);
            var extended = key is 33 or 34 or 35 or 36 or 37 or 38 or 39 or 40 or 45 or 46 or 91 or 92 or 111 or 144 or 163 or 165;
            Emit(new Input { Type = 1, Data = new Union { Keyboard = new Keyboard { Vk = scan == 0 ? key : (ushort)0, Scan = (ushort)scan, Flags = (scan == 0 ? 0u : 8u) | (down ? 0u : 2u) | (extended ? 1u : 0u) } } });
        }
        else
        {
            var flag = action switch { "mouse:left" => down ? 2u : 4u, "mouse:right" => down ? 8u : 16u, "mouse:middle" => down ? 32u : 64u, _ => throw new ArgumentException("Unknown mouse action") };
            Emit(new Input { Data = new Union { Mouse = new Mouse { Flags = flag } } });
        }
    }
    public void Move(int dx, int dy) => Emit(new Input { Data = new Union { Mouse = new Mouse { Dx = dx, Dy = dy, Flags = 1 } } });
    public void Scroll(int amount) => Emit(new Input { Data = new Union { Mouse = new Mouse { MouseData = unchecked((uint)amount), Flags = 0x800 } } });
    private static void Emit(Input input)
    {
        if (SendInput(1, in input, Marshal.SizeOf<Input>()) != 1) throw new Win32Exception(Marshal.GetLastWin32Error(), "Windows refused input. Check target privilege and game compatibility.");
    }
    [StructLayout(LayoutKind.Sequential)] private struct Input { public uint Type; public Union Data; }
    [StructLayout(LayoutKind.Explicit)] private struct Union { [FieldOffset(0)] public Mouse Mouse; [FieldOffset(0)] public Keyboard Keyboard; }
    [StructLayout(LayoutKind.Sequential)] private struct Mouse { public int Dx, Dy; public uint MouseData, Flags, Time; public UIntPtr Extra; }
    [StructLayout(LayoutKind.Sequential)] private struct Keyboard { public ushort Vk, Scan; public uint Flags, Time; public UIntPtr Extra; }
    [DllImport("user32.dll", SetLastError = true)] private static extern uint SendInput(uint count, in Input input, int size);
    [DllImport("user32.dll")] private static extern uint MapVirtualKey(uint code, uint mapType);
}
