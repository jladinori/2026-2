package icpc1.codeforces.a;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.util.StringTokenizer;

public class _003PerfectSandwiches {
    public static void main(String[] args) throws IOException {
        BufferedReader lector = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st;

        String linea = lector.readLine();
        if (linea == null) return;

        st = new StringTokenizer(linea);
        int t = Integer.parseInt(st.nextToken());

        StringBuilder salida = new StringBuilder();

        while (t-- > 0) {
            linea = lector.readLine();
            while (linea != null && linea.trim().isEmpty()) {
                linea = lector.readLine();
            }
            if (linea == null) break;

            st = new StringTokenizer(linea);
            int a = Integer.parseInt(st.nextToken());
            int b = Integer.parseInt(st.nextToken());

            if (a <= b) {
                salida.append("-1\n");
            } else {
                int maxSandwiches = Math.min(b, a - b);
                salida.append(maxSandwiches).append("\n");
            }
        }
        System.out.print(salida);
    }
}