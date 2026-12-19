package app;

import model.DataLinkNet;
import model.Params;

/** Друкує структуру мережі Петрі системи — тієї самої, на якій виконуються всі прогони. */
public class PrintNet {
    public static void main(String[] args) {
        System.out.print(new DataLinkNet(new Params()).net.structure());
    }
}
