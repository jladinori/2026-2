/*
A. One and Two
time limit per test1 second
memory limit per test256 megabytes
You are given a sequence a1,a2,…,an
. Each element of a
 is 1
 or 2
.

Find out if an integer k
 exists so that the following conditions are met.

1≤k≤n−1
, and
a1⋅a2⋅…⋅ak=ak+1⋅ak+2⋅…⋅an
.
If there exist multiple k
 that satisfy the given condition, print the smallest.

Input
Each test contains multiple test cases. The first line contains the number of test cases t
 (1≤t≤100
). Description of the test cases follows.

The first line of each test case contains one integer n
 (2≤n≤1000
).

The second line of each test case contains n
 integers a1,a2,…,an
 (1≤ai≤2
).

Output
For each test case, if there is no such k
, print −1
.

Otherwise, print the smallest possible k
. */

public class oneortwo {
    public static void main(String[] args) {
        java.util.Scanner sc = new java.util.Scanner(System.in);
        int t = sc.nextInt();
        while (t-- > 0) {
            int n = sc.nextInt();
            int[] a = new int[n];
            for (int i = 0; i < n; i++) {
                a[i] = sc.nextInt();
            }
            int sum1 = 0, sum2 = 0;
            for (int i = 0; i < n; i++) {
                sum2 += a[i];
            }
            boolean found = false;
            for (int k = 1; k < n; k++) {
                sum1 += a[k - 1];
                sum2 -= a[k - 1];
                if (sum1 == sum2) {
                    System.out.println(k);
                    found = true;
                    break;
                }
            }
            if (!found) {
                System.out.println(-1);
            }
        }
        sc.close();
    }
}
