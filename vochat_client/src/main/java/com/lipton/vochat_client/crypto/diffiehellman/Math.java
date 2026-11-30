package com.lipton.vochat_client.crypto.diffiehellman;

import java.math.BigInteger;
import java.util.ArrayList;

public class Math {
    public record Factor(BigInteger base, BigInteger power) {
    }

    public static BigInteger calcEulerFunction(BigInteger n) {
        var factorized = factorize(n);

        var result = n;
        for (var factor : factorized) {
            result = result.divide(factor.base);
            result = result.multiply(factor.base.subtract(BigInteger.ONE)); // result *= (factor.base - 1)
        }

        return result;
    }

    public static BigInteger gcd(BigInteger a, BigInteger b) {
        a = a.abs();
        b = b.abs();

        while (a.compareTo(BigInteger.ZERO) != 0 && b.compareTo(BigInteger.ZERO) != 0) { // a != 0 && b != 0
            if (b.compareTo(a) > 0) { // b > a
                var tmp = a;
                a = b;
                b = tmp;
            }

            a = a.mod(b);
        }

        return a.add(b);
    }

    public static ArrayList<Factor> factorize(BigInteger number) {
        if (number.signum() <= 0)
            throw new IllegalArgumentException("Number to factorize must be positive");

        var result = new ArrayList<Factor>();
        var divisor = BigInteger.TWO;
        while (divisor.multiply(divisor).compareTo(number) <= 0) {
            var power = BigInteger.ZERO;
            while (number.mod(divisor).compareTo(BigInteger.ZERO) == 0) { // number % divisor == 0
                power = power.add(BigInteger.ONE);
                number = number.divide(divisor);
            }

            if (power.compareTo(BigInteger.ZERO) != 0) // power != 0
                result.add(new Factor(divisor, power));

            divisor = divisor.add(BigInteger.ONE);
        }

        if (number.compareTo(BigInteger.ONE) > 0)
            result.add(new Factor(number, BigInteger.ONE));

        return result;
    }

    public static boolean isPrime(BigInteger number) {
        if (number.compareTo(BigInteger.TWO) == 0)
            return true;

        if (number.compareTo(BigInteger.ONE) <= 0 || number.mod(BigInteger.TWO).compareTo(BigInteger.ZERO) == 0) // number <= 1 || number % 2 == 0
            return false;

        for (BigInteger i = new BigInteger("3"); i.multiply(i).compareTo(number) <= 0; i = i.add(BigInteger.TWO)) { // i * i <= number
            if (number.mod(i).compareTo(BigInteger.ZERO) == 0) // number % i == 0
                return false;
        }

        return true;
    }
}
