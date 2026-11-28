package com.lipton.vochat_client.crypto.rc6;

import com.lipton.vochat_client.crypto.interfaces.AlgorithmRound;

import java.nio.ByteBuffer;

public class Rc6Round implements AlgorithmRound {
    @Override
    public void DoEncrypt(ByteBuffer block, int roundKey1, int roundKey2) {
        // roundKey1 = s[2i]
        // roundkey2 = s[2i + 1]

        var a = block.getInt();
        var b = block.getInt();
        var c = block.getInt();
        var d = block.getInt();

        var t = Integer.rotateLeft(f(b), 5);
        var u = Integer.rotateLeft(f(d), 5);

        a = Integer.rotateLeft(a ^ t, u) + roundKey1;
        c = Integer.rotateLeft(c ^ u, t) + roundKey2;

        var tmp = a;
        a = b;
        b = c;
        c = d;
        d = tmp;

        block.clear();

        block.putInt(a);
        block.putInt(b);
        block.putInt(c);
        block.putInt(d);

        block.rewind();
    }

    @Override
    public void DoDecrypt(ByteBuffer block, int roundKey1, int roundKey2) {
        // roundKey1 = s[2i]
        // roundkey2 = s[2i + 1]

        var a = block.getInt();
        var b = block.getInt();
        var c = block.getInt();
        var d = block.getInt();

        var tmp = a;
        a = d;
        d = c;
        c = b;
        b = tmp;

        var u = Integer.rotateLeft(f(d), 5);
        var t = Integer.rotateLeft(f(b), 5);

        a = Integer.rotateRight(a - roundKey1, u) ^ t;
        c = Integer.rotateRight(c - roundKey2, t) ^ u;

        block.clear();

        block.putInt(a);
        block.putInt(b);
        block.putInt(c);
        block.putInt(d);

        block.rewind();
    }

    private int f(int x) {
        return x * (2 * x + 1);
    }
}
