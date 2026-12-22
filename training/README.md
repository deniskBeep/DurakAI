# Durak AI card model training

This folder contains the reproducible training setup for a local card detector.

## Important status
The Android app does not yet contain a trained card model. The first OCR prototype is not a card recognizer. Do not treat OCR text as detected cards.

## Deck configuration
The target game uses a 24-card deck: ranks 9, 10, J, Q, K, A in four suits.
Sixes, sevens and eights are excluded. The ordered class list is in `classes.txt` and `data.yaml`.

## Trump indicator is a separate UI object
The trump indicator (the exposed card at the deck edge) must be recognized as game metadata, not as a card in the player's hand or a played card. Its suit must be supplied to the game engine. A red/black color guess is insufficient: red must be resolved to hearts or diamonds, and black to spades or clubs. Never guess the exact suit when the pip shape is unclear.

## Dataset layout
Create a dataset outside the Android app with this structure:

```
dataset/
  images/
    train/
    val/
  labels/
    train/
    val/
```

Each image needs a YOLO label file with one line per visible playing card:
`class_id x_center y_center width height`
Coordinates are normalized to 0..1. Bounding boxes should cover the visible card area. Do not annotate the trump indicator as a hand/table card; it requires a separate metadata label or classifier. For overlapping hand cards, annotate each card only when its identity and visible boundary can be determined; otherwise leave it for review rather than inventing a label.

## Classes
The card detector uses 24 classes: rank × suit.
Ranks: 9, 10, J, Q, K, A.
Suits: spades, clubs, diamonds, hearts.
Class IDs are defined in `data.yaml`.

## Train
Use Python 3.10+ on a computer with Ultralytics installed:

```bash
python -m pip install ultralytics
yolo detect train data=training/data.yaml model=yolo11n.pt imgsz=640 epochs=100 batch=8
```

Export after validation:

```bash
yolo export model=runs/detect/train/weights/best.pt format=tflite imgsz=640
```

The exported TFLite model can then be integrated into Android. Validate it on screenshots not used for training before relying on its predictions.

## Data needed
A few screenshots are not enough to train a reliable 24-class detector. Start with varied screenshots covering different hands, table positions, card rotations, overlap, and game states. Keep train and validation screenshots separate.
