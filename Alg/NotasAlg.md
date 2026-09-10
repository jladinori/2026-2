# Algoritmos

cc: el estudio de los procesos computacionales, algoritmos, y los límites fundamentales de lo computable.

### Preguntas

tiempo de cada algoritmo, uso de memoria, 

algoritmos distribuidos pararelos y secuenciales

alg

listas adyacencia
complejidad


algoritmos seriados 

bellmanford o nm
dykstra o m lg n
Johnson nm lg n
floyd warchal o n3


cormen pag 102

repasar los temas
repasar codigo y las estructuras

poner versioens de merge sort y insert sort en python y en java

algoritmos comunes quick sort, headsort, etc y en cada uno calcular el **coste amortizado** y aprender las funciones

1. (CLRS22) Exercises from 3.2-1 to 3.2-7 (pages 62-63).
2. (CLRS22) Problems 3-1, 3-2, 3-3, 3-5 (pages 71-73).
3. (S20) Exercise from 2-1 to 2-55 1 (pages 59-67).

profundizar y ejercicios de metodo sustitucion

driving funtion

arbol porque recibe esos valores

algoritmos multiplicacion de matrices, naive divide conquistar, strassen

 t n = 8 t n/2 + O_(n^2)


pag 117

pag 123

pag 128

como es merge sort tercera parte

/*pasos: comunicacion

bien: hecho ya

revisar: codigo
*/

algoritmos las vegas y montecarlo

## Semana 1

La algoritmia es la rama de la informática que estudia el diseño, análisis y optimización de algoritmos, conjuntos de instrucciones finitas y ordenadas para resolver problemas.

Definición: Un problema es tratable si admite un algoritmo de tiempo polinomial.

Definición: Un problema es intratable si requiere tiempo exponencial (o peor) en el peor caso.

**La Clase NP** (Nondeterministic Polynomial time):

Problemas cuyas soluciones pueden ser verificadas en tiempo polinomial
No necesariamente resolubles en tiempo polinomial
Incluye muchos problemas importantes y prácticos

**Reducción polinomial**
Si A ≤_P B significa:

Puedes transformar A en B en tiempo polinomial
A tiene solución ⟺ B tiene solución
Por tanto: Si B es fácil → A es fácil; Si A es difícil → B es difícil

**Definición**

![alt text](image.png)

**divide y venceras**

n/2^k = 1 (cantidad de pasos hasta caso baseO(1))
n = 2^k
k = log₂ n

### hanoi
```
hanoi(n, origen, destino, auxiliar):
    si n == 1:
        mover disco de origen a destino
    sino:
        hanoi(n-1, origen, auxiliar, destino)    # T(n-1)
        mover disco de origen a destino          # O(1)
        hanoi(n-1, auxiliar, destino, origen)    # T(n-1)
```
### Teorema maestro
Se usa para resolver recurrencias de la forma:
T(n) = a·T(n/b) + f(n)
Donde:
- a ≥ 1 = número de subproblemas
- b > 1 = factor de división
- f(n) = trabajo para dividir/combinar

## Semana 4

![alt text](image-4.png)

**Logaritmos**
<!--IMPORTANTE-->
![alt text](image-1.png)

![alt text](image-2.png)

lg(n!) = teta(nlg n)

**Suma de potencias**
![alt text](image-3.png)

**Stirling’s approximation**
![alt text](image-5.png)

El logaritmo iterado, denotado como (log estrella), es el número de veces que debes aplicar el logaritmo (en cualquier base >1) a n para obtener un número ≤ 1. Es una función de crecimiento extremadamente lento.

## Semana 5

Nota:
- cualquier potencia positiva de n domina a cualquier potencia de logaritmo. 
- *a^n* domina a *n^d* (**n^d = o(a^n)**).

**o pequeña (o):** Decimos que f(n) = o(g(n)) si f(n) crece mucho más lento que g(n). Esto significa que para cualquier constante positiva, por pequeña que sea, a partir de algún n en adelante, f(n) es menor que esa constante multiplicada por g(n). En otras palabras, el límite de f(n)/g(n) tiende a cero cuando n tiende a infinito.

**ω pequeña (ω):** Decimos que f(n) = ω(g(n)) si f(n) crece mucho más rápido que g(n). Esto significa que para cualquier constante positiva, por grande que sea, a partir de algún n en adelante, f(n) es mayor que esa constante multiplicada por g(n). En otras palabras, el límite de f(n)/g(n) tiende a infinito cuando n tiende a infinito.

## Semana 6

### Invariante de ciclo (loop invariant)

Un invariante de ciclo es una propiedad o condición que se cumple antes de cada iteración de un bucle (incluyendo la primera y la última). Se utiliza para demostrar que el algoritmo es correcto. La técnica consiste en:

1. *Inicialización*: Demostrar que la invariante se cumple justo antes de la primera iteración (normalmente con los valores iniciales de las variables).

2. *Mantenimiento*: Suponer que la invariante se cumple al inicio de una iteración. Luego ejecutar el cuerpo del bucle y demostrar que la invariante vuelve a cumplirse al final de esa iteración (antes de la siguiente).

3. *Terminación*: Demostrar que el bucle termina (por ejemplo, porque una variable aumenta o disminuye hacia un límite). Luego, usando la invariante y la condición de salida, probar que el resultado final es el deseado.

**Correctitud parcial:** Un algoritmo es parcialmente correcto si, para toda entrada legal, si el algoritmo termina, entonces el resultado producido es el correcto según la especificación. Es decir, no se garantiza que termine, pero en caso de hacerlo, lo hace bien.

**Correctitud total:** Un algoritmo es totalmente correcto si siempre termina (para toda entrada legal) y produce el resultado correcto. Es la combinación de terminación más correctitud parcial.

**Caso general:**(o "caso cualquiera"):
Se refiere al comportamiento del algoritmo sin hacer ningún supuesto sobre la entrada

**Caso promedio:**
Considera el tiempo esperado cuando la entrada se elige al azar según una distribución de probabilidad (generalmente uniforme sobre todas las posibles entradas). Se calcula el valor esperado del número de operaciones.

### Insert sort

Idea: Recorre el arreglo desde el segundo elemento hasta el final. En cada paso, toma el elemento actual (key) y lo inserta en la posición correcta dentro de la parte ya ordenada que está a su izquierda, desplazando los elementos mayores una posición a la derecha.

### Merge sort

Idea: Aplica divide y vencerás.

Dividir el arreglo en dos mitades.

Ordenar recursivamente cada mitad.

Mezclar (merge) las dos mitades ordenadas en una sola.


### Metodo de Sustitucion

