import argparse
import csv
from pathlib import Path
import numpy as np
from sklearn.metrics import accuracy_score, confusion_matrix, f1_score
from sklearn.model_selection import LeaveOneOut, PredefinedSplit
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler
from sklearn.svm import SVC

METHOD_FOLDERS = {
    "art": "=ART",
    "gfd": "=GFD",
    "zrk": "=Zernike7",
    "yng": "=Yang",
    "sa": "=SA",
}


def load_dataset(root_folder: str, method: str, num_classes: int):
    folder = Path(root_folder) / METHOD_FOLDERS[method]
    if not folder.is_dir():
        raise FileNotFoundError(f"Dossier introuvable : {folder.resolve()}")

    X, y, folds_4 = [], [], []
    for class_id in range(1, num_classes + 1):
        for sample_id in range(1, 13):
            filepath = folder / f"s{class_id:02d}n{sample_id:03d}.{method}"
            with open(filepath, "r", encoding="utf-8") as f:
                features = [float(line.strip()) for line in f if line.strip()]
            X.append(features)
            y.append(class_id)
            folds_4.append((sample_id - 1) % 4)

    return np.array(X, dtype=float), np.array(y, dtype=int), np.array(folds_4, dtype=int)


def make_svm():
    return make_pipeline(
        StandardScaler(),
        SVC(kernel="rbf", C=10.0, gamma="scale"),
    )


def evaluate_cv(X, y, splitter, num_classes: int):
    y_pred = np.zeros_like(y)
    for train_idx, test_idx in splitter.split(X, y):
        clf = make_svm()
        clf.fit(X[train_idx], y[train_idx])
        y_pred[test_idx] = clf.predict(X[test_idx])

    acc = accuracy_score(y, y_pred) * 100.0
    macro_f1 = f1_score(y, y_pred, average="macro", zero_division=0)
    cm = confusion_matrix(y, y_pred, labels=list(range(1, num_classes + 1)))
    return acc, macro_f1, cm


def main():
    parser = argparse.ArgumentParser(description="Etape 2.d : SVM sur SharvitB2")
    parser.add_argument("--root", default="=Signatures", help="Dossier racine des données")
    parser.add_argument("--csv", default="step2d_svm_results.csv", help="Fichier CSV de sortie")
    args = parser.parse_args()

    methods = list(METHOD_FOLDERS.keys())

    # 1. Evaluation sur 6 classes (LOOCV et Stratified 4-Fold)
    print("=== ETAPE 2.d : SVM (RBF) SUR 6 CLASSES ===")
    print(f"{'Methode':<8} | {'LOOCV Acc':>10} | {'LOOCV F1':>9} | {'4-Fold Acc':>10} | {'4-Fold F1':>9}")
    print("-" * 58)

    best_acc, best_method, best_cm = -1.0, "", None

    for method in methods:
        X, y, folds_4 = load_dataset(args.root, method, num_classes=6)
        acc_loo, f1_loo, cm_loo = evaluate_cv(X, y, LeaveOneOut(), num_classes=6)
        acc_4f, f1_4f, _ = evaluate_cv(X, y, PredefinedSplit(test_fold=folds_4), num_classes=6)

        print(f"{method.upper():<8} | {acc_loo:9.2f}% | {f1_loo:9.4f} | {acc_4f:9.2f}% | {f1_4f:9.4f}")
        if acc_loo > best_acc:
            best_acc, best_method, best_cm = acc_loo, method.upper(), cm_loo

    print(f"\nMeilleure methode SVM (LOOCV, 6 classes) : {best_method} ({best_acc:.2f}%)")
    print("     " + "".join(f"S{c:02d}  " for c in range(1, 7)))
    for i in range(6):
        print(f"S{i + 1:02d} |" + "".join(f"{best_cm[i, j]:3d}  " for j in range(6)))

    # 2. Passage a l'echelle : 6, 12 et 18 classes (LOOCV)
    print("\n=== PASSAGE A L'ECHELLE SVM (6, 12, 18 CLASSES) ===")
    print(f"{'Methode':<12} | {'6 classes':>10} | {'12 classes':>10} | {'18 classes':>10} | {'Chute':>9}")
    print("-" * 62)

    with open(args.csv, "w", newline="", encoding="utf-8") as f:
        writer = csv.writer(f, delimiter=";")
        writer.writerow(["Methode", "6_classes", "12_classes", "18_classes"])

        for method in methods:
            accs = {}
            for nc in (6, 12, 18):
                X, y, _ = load_dataset(args.root, method, num_classes=nc)
                accs[nc], _, _ = evaluate_cv(X, y, LeaveOneOut(), num_classes=nc)

            drop = accs[18] - accs[6]
            print(f"SVM_{method.upper():<8} | {accs[6]:9.2f}% | {accs[12]:9.2f}% | {accs[18]:9.2f}% | {drop:+8.2f}%")
            writer.writerow([f"SVM_{method.upper()}", f"{accs[6]:.2f}", f"{accs[12]:.2f}", f"{accs[18]:.2f}"])


if __name__ == "__main__":
    main()