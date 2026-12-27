# GGP: General Game Player

English | [Español](README.es.md)

Degree project (Trabajo Terminal) 2027-A178, Escuela Superior de Cómputo (ESCOM), Instituto Politécnico Nacional (IPN), Mexico.

**Development of a General Game Player (GGP) using a rule description language for perfect-information games**

## Description

A General Game Player is an agent that can play different games without being programmed for each one: it receives the rules in a file and decides how to play from them.

This project proposes the design and implementation of a GGP for discrete, deterministic, turn-based games with perfect information. The rules of each game are written in GDL (Game Description Language) and kept separate from the decision engine. From that file, the system is expected to:

1. Interpret and validate the rules.
2. Build an internal representation of the game.
3. Generate the legal moves and apply the transitions.
4. Recognize terminal states and their utility.
5. Choose actions using Minimax search with alpha-beta pruning.

It will be validated with Tic-Tac-Toe, as a complete functional case, and Chess, as a more complex one. Switching games must depend only on the rules file, with no changes to the core.

## Status

Work in progress.

| Component | Technology | Status |
| --- | --- | --- |
| Interface (`front/`) | Python with Tkinter | Runs with a recorded demo |
| Interpreter (`back/`) | Java | Reads and validates the rules, and answers what each player can do, where a move leads and who wins |
| Full game exploration and decision engine | Java | Pending |
| Evaluator | Python, python-chess and Stockfish | Pending |

The interface is not connected to the core yet, so it does not validate rules or play on its own: it shows sample matches and results. There are no experimental results for the agent so far.

## Structure

| Path | Contents |
| --- | --- |
| `front/interfaz/` | Window, views and JSON channel to the core |
| `front/juegos/` | Game descriptions in GDL |
| `front/visuales/` | How each game is drawn |
| `front/datos/` | Demo, evaluation sets and sample data |
| `back/` | Core in Java, built with Maven |
| [`BITACORA.md`](BITACORA.md) | Progress and test log linked to the project schedule (in Spanish) |

## Running the interface

Requires Python with Tkinter. It was tested with Python 3.12 on Windows 11 and needs no additional packages. From the project root:

```powershell
cd front
python -m interfaz
```

The interface is in Spanish.

## Checking a rules file

Requires JDK 21 and Maven. It checks the form of the rules and whether they make sense as a game, and reports the line and column of each error. Errors of form, such as a missing parenthesis, are reported one at a time. If the file is correct, it shows the players, the initial state and the actions each player can choose. From the project root:

```powershell
cd back
mvn test
java -cp target/classes ggp.Main ../front/juegos/gato.gdl
```

## Authors

- Edgar Sánchez Catarino
- Gustavo Linares Villegas

Advisor: Dr. Enrique Escalante Notario
