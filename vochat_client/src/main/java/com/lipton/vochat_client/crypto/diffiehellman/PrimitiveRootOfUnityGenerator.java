package com.lipton.vochat_client.crypto.diffiehellman;


import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class PrimitiveRootOfUnityGenerator {
    public static List<BigInteger> generate(BigInteger mod) {
        return generate(mod, false);
    }

    public static List<BigInteger> generate(BigInteger mod, boolean isPrime) {
        checkMod(mod);

        var eulerFunction = isPrime ? mod.subtract(BigInteger.ONE) : Math.calcEulerFunction(mod);

        var firstPrimitiveRootOfUnity = calcFirstPrimitiveRootOfUnity(mod, eulerFunction, isPrime);
        if (firstPrimitiveRootOfUnity.compareTo(BigInteger.ZERO) == 0)
            throw new RuntimeException("Internal error: the first primitive root of unity not found!");

        return generateAllPrimitiveRootsOfUnity(firstPrimitiveRootOfUnity, eulerFunction, mod);
    }

    public static BigInteger generateFirst(BigInteger mod) {
        return generateFirst(mod, false);
    }

    public static BigInteger generateFirst(BigInteger mod, boolean isPrime) {
        var eulerFunction = isPrime ? mod.subtract(BigInteger.ONE) : Math.calcEulerFunction(mod);

        return calcFirstPrimitiveRootOfUnity(mod, eulerFunction, isPrime);
    }

    private static BigInteger calcFirstPrimitiveRootOfUnity(BigInteger mod, BigInteger eulerFunction, boolean isPrime) {
        List<Math.Factor> factorizedEulerFunction;
        if (isPrime) {
            factorizedEulerFunction = new ArrayList<>();
            factorizedEulerFunction.add(new Math.Factor(eulerFunction, BigInteger.ONE));
        } else
            factorizedEulerFunction = Math.factorize(eulerFunction);

        for (BigInteger g = BigInteger.ONE; g.compareTo(mod) < 0; g = g.add(BigInteger.ONE)) {
            if (Math.gcd(g, mod).compareTo(BigInteger.ONE) != 0) // gcd != 1
                continue;

            var flag = true;
            for (var factor : factorizedEulerFunction) {
                var base = factor.base();
                if (g.modPow(eulerFunction.divide(base), mod).compareTo(BigInteger.ONE) == 0) {
                    flag = false;
                    break;
                }
            }

            if (flag)
                return g;
        }

        return BigInteger.ZERO;
    }

    private static List<BigInteger> generateAllPrimitiveRootsOfUnity(BigInteger root, BigInteger eulerFunction, BigInteger mod) {
        var result = new ArrayList<BigInteger>();

        result.add(root);

        for (BigInteger k = BigInteger.TWO; k.compareTo(eulerFunction) < 0; k = k.add(BigInteger.ONE)) {
            if (Math.gcd(k, eulerFunction).compareTo(BigInteger.ONE) != 0)
                continue;

            result.add(root.modPow(k, mod));
        }

        return result;
    }

    private static void checkMod(BigInteger mod) {
        if (Objects.equals(mod, BigInteger.TWO) || Objects.equals(mod, new BigInteger("4")))
            return;

        var factorized = Math.factorize(mod);
        if (factorized.size() == 1) {
            var a = factorized.getFirst().base();
            if (a.compareTo(BigInteger.TWO) != 0 && Math.isPrime(a))
                return;

            throw new IllegalArgumentException(String.format("mod %s not supported, support 2, 4, p^k, 2*p^k", mod));
        }

        if (factorized.size() == 2) {
            var a = factorized.getFirst();
            var b = factorized.get(1);

            if (checkMod(a, b) || checkMod(b, a))
                return;

            throw new IllegalArgumentException(String.format("mod %s not supported, support 2, 4, p^k, 2*p^k", mod));
        }

        throw new IllegalArgumentException(String.format("mod %s not supported, support 2, 4, p^k, 2*p^k", mod));
    }

    private static boolean checkMod(Math.Factor a, Math.Factor b) {
        return a.base().compareTo(BigInteger.TWO) == 0 && a.power().compareTo(BigInteger.ONE) == 0 && Math.isPrime(b.base());
    }
}
