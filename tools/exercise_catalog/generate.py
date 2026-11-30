#!/usr/bin/env python3
"""Génère le catalogue d'exercices embarqué dans l'application, avec validation stricte.

Usage : python3 tools/exercise_catalog/generate.py
Sortie : core/data/src/main/assets/exercise_catalog.json
Incrémentez CATALOG_VERSION à chaque modification du contenu : l'application mettra à jour sa base.
"""
import json
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent))
import cardio_mobility, extras, lower_body_core, upper_body  # noqa: E402

CATALOG_VERSION = 1

CATEGORIES = {"STRENGTH", "CARDIO", "MOBILITY", "CORE"}
PATTERNS = {"HORIZONTAL_PUSH", "VERTICAL_PUSH", "HORIZONTAL_PULL", "VERTICAL_PULL", "SQUAT", "HINGE", "LUNGE",
            "ISOLATION_UPPER", "ISOLATION_LOWER", "CORE", "CARRY", "FULL_BODY", "CARDIO_STEADY",
            "CARDIO_INTERVAL", "PLYOMETRIC", "MOBILITY", "STRETCH", "STABILITY", "BREATHING"}
MUSCLES = {"CHEST", "LATS", "UPPER_BACK", "TRAPS", "SHOULDERS", "BICEPS", "TRICEPS", "FOREARMS", "ABS",
           "OBLIQUES", "LOWER_BACK", "GLUTES", "QUADS", "HAMSTRINGS", "ADDUCTORS", "HIP_ABDUCTORS", "CALVES",
           "HIP_FLEXORS", "NECK", "CARDIO", "FULL_BODY"}
EQUIPMENT = {"DUMBBELLS", "BARBELL", "KETTLEBELL", "RESISTANCE_BANDS", "MACHINES", "BENCH", "PULL_UP_BAR",
             "STATIONARY_BIKE", "TREADMILL", "ROWER", "BICYCLE", "JUMP_ROPE", "YOGA_MAT"}
AREAS = {"NECK", "SHOULDER", "ELBOW", "WRIST", "UPPER_BACK", "LOWER_BACK", "HIP", "KNEE", "ANKLE"}


def validate(exercises):
    errors = []
    ids = [e["id"] for e in exercises]
    dupes = {i for i in ids if ids.count(i) > 1}
    if dupes:
        errors.append(f"identifiants en double : {dupes}")
    names = [e["nameFr"].lower() for e in exercises]
    if len(set(names)) != len(names):
        errors.append("noms français en double")
    known = set(ids)
    for e in exercises:
        p = e["id"]
        check = [
            (e["category"] in CATEGORIES, "catégorie"),
            (e["pattern"] in PATTERNS, "schéma"),
            (e["primaryMuscle"] in MUSCLES, "muscle principal"),
            (set(e["secondaryMuscles"]) <= MUSCLES, "muscles secondaires"),
            (e["primaryMuscle"] not in e["secondaryMuscles"], "principal répété en secondaire"),
            (e["difficulty"] in (1, 2, 3), "difficulté"),
            (set(e["equipment"]) <= EQUIPMENT, "matériel"),
            (set(e["stressedAreas"]) <= AREAS, "zones"),
            (len(e["instructions"]) >= 3, "au moins 3 étapes"),
            (len(e["commonMistakes"]) >= 1, "au moins 1 erreur fréquente"),
            (all(s.strip() for s in e["instructions"] + e["commonMistakes"]), "texte vide"),
            (e["description"].endswith("."), "description terminée par un point"),
            (e["sets"] >= 1 and e["restSec"] >= 0, "dose"),
        ]
        for ok, what in check:
            if not ok:
                errors.append(f"{p} : {what}")
        for key in ("easierVariant", "harderVariant"):
            v = e[key]
            if v["exerciseId"] is not None and v["exerciseId"] not in known:
                errors.append(f"{p} : variante inconnue {v['exerciseId']}")
            if v["exerciseId"] == p:
                errors.append(f"{p} : variante vers lui-même")
    if len(exercises) < 150:
        errors.append(f"seulement {len(exercises)} exercices (minimum 150)")
    return errors


def main():
    exercises = (upper_body.EXERCISES + lower_body_core.EXERCISES
                 + cardio_mobility.EXERCISES + extras.EXERCISES)
    errors = validate(exercises)
    if errors:
        print("\n".join(errors), file=sys.stderr)
        sys.exit(1)
    root = pathlib.Path(__file__).resolve().parents[2]
    out = root / "core/data/src/main/assets/exercise_catalog.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({"version": CATALOG_VERSION, "exercises": exercises},
                              ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    by_cat = {}
    for e in exercises:
        by_cat[e["category"]] = by_cat.get(e["category"], 0) + 1
    print(f"{len(exercises)} exercices -> {out.relative_to(root)} {by_cat}")


if __name__ == "__main__":
    main()
