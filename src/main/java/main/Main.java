package main;

import main.cli.CliApp;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) {
        CliApp.createDefault(
                new BufferedReader(new InputStreamReader(System.in)),
                System.out
        ).run();
    }
}