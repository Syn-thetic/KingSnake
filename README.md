
# KingSnake

An experimental bot that autoplays the classic game Snake at real time. Through the modification of Hamiltonian paths, semi-optimal play is achieved while preventing failure in all tested cases.


## Run Locally

Download the attached .jar file and run the file in terminal with:

```bash
  java -jar "path/to/KingSnake.jar" [BOARD SIZE] [GAME SPEED] [NODE STORAGE SIZE]
```
\
For the given parameters,\
[BOARD SIZE] must be an even positive integer, and determines the height and width of the game board.\
[GAME SPEED] must be a positive integer, and determines the minimum amount of time in milliseconds before a move is made.\
[NODE STORAGE SIZE] must be an integer. If it is positive, it determines the number of concurrent paths that can be considered by the bot before a move is made. If it is negative, the bot will immediately make a move after [GAME SPEED] milliseconds have elapsed.



## Methods

This bot intelligently modifies an initial Hamiltonian path to create a more direct path between the snake's head and randomly placed eggs.

Each n by n board is controlled by an (n-1) by (n-1) boolean array, with the Hamiltonian path existing on the boundary of opposing cells.

For example, the array with the following cells:
```
▓▓▓▓▓▓▓▓▓▓
░░▓▓░░░░▓▓
▓▓▓▓▓▓░░░░
▓▓░░▓▓▓▓▓▓
▓▓░░▓▓░░▓▓
```
produces the following path:
```
┌─────────┐
└─┐ ┌───┐ │
┌─┘ └─┐ └─┘
│ ┌─┐ └───┐
│ │ │ ┌─┐ │
└─┘ └─┘ └─┘
```
Note that all active nodes are connected contiguously with no loops.

Subsequently, a path segment can be created by inverting cells. This will either create a loop which must be broken by inverting a different cell:
```
▓▓▓▓▓▓▓▓▓▓    ▓▓▓▓▓▓▓▓▓▓    ▓▓▓▓▓▓▓▓▓▓
░░▓▓░░░░▓▓    ░░▓▓░░░░▓▓    ░░▓▓░░░░▓▓
▓▓▓▓▓▓░░░░ -> ▓▓▓▓▓▓░░░░ -> ▓▓▓▓▓▓░░░░
▓▓░░▓▓▓▓▓▓    ▓▓░░▓▓▓▓▓▓    ░░░░▓▓▓▓▓▓
▓▓░░▓▓░░▓▓    ▓▓▓▓▓▓░░▓▓    ▓▓▓▓▓▓░░▓▓
```
or it will create an island which again must be broken by inverting a cell:
```
▓▓▓▓▓▓▓▓▓▓    ▓▓▓▓░░▓▓▓▓    ▓▓▓▓░░▓▓▓▓
░░▓▓░░░░▓▓    ░░▓▓░░░░▓▓    ░░▓▓░░░░▓▓
▓▓▓▓▓▓░░░░ -> ▓▓▓▓▓▓░░░░ -> ▓▓▓▓▓▓░░▓▓
▓▓░░▓▓▓▓▓▓    ▓▓░░▓▓▓▓▓▓    ▓▓░░▓▓▓▓▓▓
▓▓░░▓▓░░▓▓    ▓▓░░▓▓░░▓▓    ▓▓░░▓▓░░▓▓
```
Paths are generated based on A* search, which is run after each movement to identify important changes in the usable graph and improve the current path while theoretically limiting excessive time per move.
## Limitations

* The bot struggles when optimizing for scenarios with multiple similar paths.
* New paths can never increase the distance to the egg. While this completely prevents any infinite loops, it is often inflexible and prevents helpful detours that would otherwise fill cavities.
* The bot avoids paths that intersect the snake, even in some scenarios where it would easily be able to avoid self-intersection within the required distance. Some exceptions have been added to address specific occurrences, a more thorough system is needed to fully address this issue.
## Acknowledgements

Inspired by AlphaPhoenix's implementation of the same problem. Linked code was not used, but was included for the sake of completeness.
 - [How to Win Snake: The UNKILLABLE Snake AI (Youtube)](https://www.youtube.com/watch?v=TOpBcfbAgPg)

 - [Snake_AI_(2020a)_DHCR_with_strategy (Github)](https://github.com/BrianHaidet/AlphaPhoenix/tree/master/Snake_AI_\(2020a\)_DHCR_with_strategy)

