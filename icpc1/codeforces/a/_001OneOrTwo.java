package icpc1.codeforces.a;
import java.util.Scanner;

public class _001OneOrTwo {
    public static void main(String[] args) {
        Scanner sc = new java.util.Scanner(System.in);
        int t = sc.nextInt();
        while (t-- > 0) {
            int n = sc.nextInt();
            int[] a = new int[n];
            
            int totalDoses = 0;
            for (int i = 0; i < n; i++) {
                a[i] = sc.nextInt();
                if (a[i] == 2) {
                    totalDoses++;
                }
            }
            
            int dosesIzquierda = 0;
            boolean found = false;
            
            for (int k = 1; k < n; k++) {
                if (a[k - 1] == 2) {
                    dosesIzquierda++;
                }
                
                int dosesDerecha = totalDoses - dosesIzquierda;

                if (dosesIzquierda == dosesDerecha) {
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
