using System.Buffers.Binary;

namespace Nova.Core;

public enum PadOperation : byte { Initialize=1, Activate=2, State=3, Deactivate=4, Ping=5, Shutdown=6, Ready=129, Ok=130, Error=255 }
public readonly record struct PadFrame(PadOperation Operation,long Sequence,long SentAt,GamepadState State=default);

/// <summary>Fixed-size local IPC. No paths, strings, credentials or arbitrary commands.</summary>
public static class GamepadBridgeProtocol
{
    public const int Size=40;
    public static byte[] Encode(PadFrame frame)
    {
        if(!Enum.IsDefined(frame.Operation) || frame.Sequence<1 || frame.SentAt<0)throw new FormatException("Bridge header");
        frame.State.Validate();
        if(frame.Operation!=PadOperation.State && frame.State!=default)throw new FormatException("Unexpected bridge state");
        var bytes=new byte[Size];"NVP1"u8.CopyTo(bytes);bytes[4]=(byte)frame.Operation;
        BinaryPrimitives.WriteInt64LittleEndian(bytes.AsSpan(8),frame.Sequence);BinaryPrimitives.WriteInt64LittleEndian(bytes.AsSpan(16),frame.SentAt);
        BinaryPrimitives.WriteUInt16LittleEndian(bytes.AsSpan(24),(ushort)frame.State.Buttons);bytes[26]=(byte)frame.State.Lt;bytes[27]=(byte)frame.State.Rt;
        BinaryPrimitives.WriteInt16LittleEndian(bytes.AsSpan(28),(short)frame.State.Lx);BinaryPrimitives.WriteInt16LittleEndian(bytes.AsSpan(30),(short)frame.State.Ly);
        BinaryPrimitives.WriteInt16LittleEndian(bytes.AsSpan(32),(short)frame.State.Rx);BinaryPrimitives.WriteInt16LittleEndian(bytes.AsSpan(34),(short)frame.State.Ry);
        return bytes;
    }
    public static PadFrame Decode(ReadOnlySpan<byte> bytes)
    {
        if(bytes.Length!=Size || !bytes[..4].SequenceEqual("NVP1"u8) || bytes[5]!=0 || bytes[6]!=0 || bytes[7]!=0 || BinaryPrimitives.ReadUInt32LittleEndian(bytes[36..])!=0)throw new FormatException("Bridge frame");
        var frame=new PadFrame((PadOperation)bytes[4],BinaryPrimitives.ReadInt64LittleEndian(bytes[8..]),BinaryPrimitives.ReadInt64LittleEndian(bytes[16..]),
            new GamepadState(BinaryPrimitives.ReadUInt16LittleEndian(bytes[24..]),BinaryPrimitives.ReadInt16LittleEndian(bytes[28..]),BinaryPrimitives.ReadInt16LittleEndian(bytes[30..]),
                BinaryPrimitives.ReadInt16LittleEndian(bytes[32..]),BinaryPrimitives.ReadInt16LittleEndian(bytes[34..]),bytes[26],bytes[27]));
        _=Encode(frame);return frame;
    }
}
