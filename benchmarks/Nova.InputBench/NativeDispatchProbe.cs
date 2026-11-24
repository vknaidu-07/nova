using System.Runtime.InteropServices;

internal static class NativeDispatchProbe
{
    // count=0 deliberately injects NOTHING. This measures marshalling/allocation
    // overhead only, not real SendInput delivery or game rendering latency.
    internal static uint ArrayCall()=>ArrayInput(0,[new Input()],Marshal.SizeOf<Input>());
    internal static uint ReferenceCall(){var input=new Input();return ReferenceInput(0,in input,Marshal.SizeOf<Input>());}
    [DllImport("user32.dll",EntryPoint="SendInput")]private static extern uint ArrayInput(uint count,Input[] inputs,int size);
    [DllImport("user32.dll",EntryPoint="SendInput")]private static extern uint ReferenceInput(uint count,in Input input,int size);
    [StructLayout(LayoutKind.Sequential)]private struct Input {public uint Type;public Union Data;}
    [StructLayout(LayoutKind.Explicit)]private struct Union {[FieldOffset(0)]public Mouse Mouse;[FieldOffset(0)]public Keyboard Keyboard;}
    [StructLayout(LayoutKind.Sequential)]private struct Mouse {public int Dx,Dy;public uint MouseData,Flags,Time;public UIntPtr Extra;}
    [StructLayout(LayoutKind.Sequential)]private struct Keyboard {public ushort Vk,Scan;public uint Flags,Time;public UIntPtr Extra;}
}
