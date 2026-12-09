# Retail Stock Optimisation

## Introduction

Retail Stock Optimisation is a Java application for managing inventory, demand,
distribution centres, and replenishment requests. It demonstrates data
structures and algorithms such as heaps, merge sort, binary search trees,
queues, and stock allocation planning.

The project can run as a console demo, an interactive console application, or
a Swing graphical application.

## Requirements

- Java 21 or newer
- Apache Maven

## How to Run

Build and run the tests:

```bash
mvn clean test
```

Compile and run the default console demo:

```bash
mvn compile
java -cp target/classes com.retailopt.app.Main
```

Run the interactive console:

```bash
java -cp target/classes com.retailopt.app.Main --interactive
```

Run the graphical interface:

```bash
java -cp target/classes com.retailopt.app.Main --gui
```

The GUI option requires a desktop display.

To use the larger sample data set, append `--large` to a run command:

```bash
java -cp target/classes com.retailopt.app.Main --interactive --large
```
