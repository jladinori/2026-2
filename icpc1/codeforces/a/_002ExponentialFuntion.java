package icpc1.codeforces.a;

/*Exponential Equation
time limit per test1 second
memory limit per test256 megabytes
You are given an integer n
.

Find any pair of integers (x,y)
 (1≤x,y≤n
) such that xy⋅y+yx⋅x=n
.

Input
The first line contains a single integer t
 (1≤t≤104
) — the number of test cases.

Each test case contains one line with a single integer n
 (1≤n≤109
).

Output
For each test case, if possible, print two integers x
 and y
 (1≤x,y≤n
). If there are multiple answers, print any.


Otherwise, print −1
. */

import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;

public class _002ExponentialFuntion {
    private static final long LIMIT = 1_000_000_000L;

    private static long power(int base, int exponent) {
        long result = 1;

        for (int i = 0; i < exponent; i++) {
            if (result > LIMIT / base) {
                return LIMIT + 1;
            }
            result *= base;
        }

        return result;
    }

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        Map<Long, String> answers = new HashMap<>();

        for (int x = 2; x <= 30; x++) {
            for (int y = 2; y <= 30; y++) {
                long xToY = power(x, y);
                long yToX = power(y, x);

                if (xToY > LIMIT / y || yToX > LIMIT / x) {
                    continue;
                }

                long value = xToY * y + yToX * x;
                if (value <= LIMIT) {
                    answers.putIfAbsent(value, x + " " + y);
                }
            }
        }

        int t = sc.nextInt();
        StringBuilder output = new StringBuilder();

        while (t-- > 0) {
            long n = sc.nextLong();

            if (n % 2 == 0) {
                output.append("1 ").append(n / 2).append('\n');
            } else {
                output.append(answers.getOrDefault(n, "-1")).append('\n');
            }
        }

        System.out.print(output);
        sc.close();
    }
}
