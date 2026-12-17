# Durak AI card model training

This folder contains the reproducible training setup for a local card detector.

## Important status
The Android app does not yet contain a trained card model. The first OCR prototype is not a card recognizer. Do not treat OCR text as detected cards.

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

Each image needs a YOLO label file with one line per visible card:
`class_id x_center y_center width height`
Coordinates are normalized to 0..1. Bounding boxes should cover the visible card area. For overlapping hand cards, annotate each card only when its identity and visible boundary can be determined; otherwise mark it as an occluded/uncertain example for later review rather than inventing a label.

## Classes
The model uses 36 classes: rank × suit.
Ranks: 6, 7, 8, 9, 10, J, Q, K, A.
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
A couple of screenshots are not enough to train a reliable 36-class detector. Start with varied screenshots covering different hands, table positions, card rotations, overlap, and game states. Keep train and validation screenshots separate.
