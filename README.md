# Імітаційна модель системи передачі даних із резервною апаратурою

Код до курсової роботи «Моделювання систем»: імітаційна модель системи передачі даних A → B → C
із резервною апаратурою на основі стохастичної мережі Петрі (власний рушій на Java) та експериментальне дослідження моделі.

## Склад
- `src/petri` — універсальний рушій стохастичних мереж Петрі;
- `src/model` — мережа Петрі системи (`DataLinkNet`), параметри й результати;
- `src/app` — верифікація варіюванням вхідних змінних і протокол подій (`Verify`), друк структури мережі (`PrintNet`), перехідний період (`Transient`), експерименти (`Experiments`), статистика (`Stats`);
- `lib` — Apache Commons Math 3.6.1;
- `результати` — вихідні файли експериментів і протокол подій.

## Збірка та запуск (JDK 25)
```
javac -cp lib/commons-math3-3.6.1.jar -d out -encoding UTF-8 src/petri/*.java src/model/*.java src/app/*.java
java -cp out:lib/commons-math3-3.6.1.jar app.Verify
java -cp out:lib/commons-math3-3.6.1.jar app.PrintNet > результати/структура_мережі.txt
java -cp out:lib/commons-math3-3.6.1.jar app.Transient
java -cp out:lib/commons-math3-3.6.1.jar app.Experiments <base|dist|threshold|factorial|anova|offlevel|proposals>
```
