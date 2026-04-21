# 🌊 Ford-Fulkerson Max Flow Visualizer

An interactive **Java Swing** desktop application that visually simulates the **Ford-Fulkerson algorithm** for computing maximum flow in a directed graph network.

## 📸 Features

- **Step-by-step simulation** of the Ford-Fulkerson algorithm (BFS-based / Edmonds-Karp)
- **Visual graph editor** — add/remove nodes and edges interactively
- **Residual graph display** with forward and backward edge visualization
- Augmenting path highlighting with flow values
- Preloaded sample: City Water Distribution Network
- Customizable source/sink selection
- Trace log and flow summary panels

## 🚀 Getting Started

### Prerequisites
- Java 8 or higher (JDK)

### Run

```bash
# Compile
javac src/MaxFlowVisualizer.java -d out/

# Run
java -cp out src.MaxFlowVisualizer
```

## 🧠 Algorithm

This visualizer implements the **Edmonds-Karp** variant of Ford-Fulkerson using **BFS** to find augmenting paths in the residual graph.

**Time Complexity:** `O(VE²)`

## 🖥️ Usage

| Button | Action |
|--------|--------|
| Step | Execute one BFS augmentation step |
| Run All | Complete the algorithm instantly |
| Reset | Restart from the beginning |
| Add Node/Edge | Edit graph interactively |

## 📸 Preview
![Preview](<img width="1918" height="1021" alt="Preview" src="https://github.com/user-attachments/assets/fd419ca2-efc9-4334-b959-92ea5fd8b65d" />
)
