"""Petit DSL pour décrire les exercices de façon compacte et lisible."""
import re

DOSE = re.compile(r"^(\d+)x(\d+)(?:-(\d+))?(s|min)?(/c)? r(\d+)$")


def E(id, fr, en, category, pattern, primary, secondary, difficulty, equipment, description,
      steps, mistakes, easier, harder, dose, stressed):
    m = DOSE.match(dose)
    if not m:
        raise ValueError(f"{id}: dose invalide « {dose} »")
    sets, lo, hi, unit, per_side, rest = m.groups()
    lo, hi = int(lo), int(hi or lo)
    timed = unit is not None
    factor = 60 if unit == "min" else 1
    return {
        "id": id, "nameFr": fr, "nameEn": en, "category": category, "pattern": pattern,
        "primaryMuscle": primary, "secondaryMuscles": secondary, "difficulty": difficulty,
        "equipment": equipment, "description": description, "instructions": steps,
        "commonMistakes": mistakes,
        "easierVariant": variant(easier), "harderVariant": variant(harder),
        "measurement": "DURATION" if timed else "REPS",
        "sets": int(sets),
        "repsMin": None if timed else lo, "repsMax": None if timed else hi,
        "durationMinSec": lo * factor if timed else None, "durationMaxSec": hi * factor if timed else None,
        "restSec": int(rest), "perSide": per_side is not None,
        "stressedAreas": stressed,
    }


def variant(v):
    if v.startswith("~"):
        return {"exerciseId": None, "label": v[1:]}
    return {"exerciseId": v, "label": None}
