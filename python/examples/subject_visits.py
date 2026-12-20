"""One simulated subject in two visits six months apart, with the same exams in both (issue #130).

    REMOTO_JAR=remoto-cli/target/remoto-cli.jar python python/examples/subject_visits.py --out ../visits

The subject comes from ``projectfr-h-reflex-m-wave-calibrated`` with a seed of the subject and a
height. The first visit is that of the base scenario. In the second, ``--loss`` of the motoneurons of
the soleus are gone, from the largest down, and the units that stay adopted ``--reinnervation`` of
their fibres. **The numbers of the disease are chosen for the example**, not taken from a person or
from a study, and the six months do nothing by themselves: the model has no time of its own for a
disease.

Each visit has the M wave of the soleus, the recruitment curve of its H reflex and a series of
F waves, each stimulus a run of its own. The folder keeps every run, the ``visit.json`` of each visit
(the seed and the SHA-256 of the scenario of every run, and the measures) and ``subject.json``, from
which ``Subject.load`` gives the subject back. Runs already there are read and not run again. At the
end the script checks the files against the records and prints the measures of the two visits side by
side.
"""

import argparse
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import ExamProtocol, Subject, verify_visit  # noqa: E402

BASE = Path(__file__).resolve().parents[2] / "scenarios" / "projectfr-h-reflex-m-wave-calibrated.json"


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--out", required=True)
    p.add_argument("--subject-seed", type=int, default=7)
    p.add_argument("--height-m", type=float, default=1.80)
    p.add_argument("--loss", type=float, default=0.4, help="lost fraction of the motoneurons at the second visit")
    p.add_argument("--reinnervation", type=float, default=0.6, help="fraction of their fibres that was adopted")
    p.add_argument("--h-amplitudes-ma", type=float, nargs="+", default=[14, 16, 18, 20, 24])
    p.add_argument("--f-stimuli", type=int, default=10)
    p.add_argument("--jobs", type=int, default=2)
    args = p.parse_args(argv)

    subject = Subject(BASE, "S01", subject_seed=args.subject_seed, height_m=args.height_m)
    exams = [ExamProtocol.m_wave("SOL"), ExamProtocol.h_reflex("SOL", args.h_amplitudes_ma), ExamProtocol.f_wave("SOL", args.f_stimuli)]
    subject.add_visit("2026-01-15", exams=exams)
    subject.add_visit("2026-07-15", exams=exams, disease={"motoneuronLoss": {"SOL": args.loss},
                                                          "reinnervation": {"SOL": args.reinnervation}})
    records = subject.run(args.out, jobs=args.jobs)

    for record in records:
        problems = verify_visit(record.path)
        runs = sum(len(exam["runs"]) for exam in record.data["results"].values())
        print(f"{record.date}: {runs} runs, " + ("the files are those of the record" if not problems
                                                 else "; ".join(problems)))
    print(f"\n{'exam':14}{'measure':22}" + "".join(f"{r.date:>12}" for r in records))
    for exam, values in records[0].measures.items():
        for measure in values:
            row = [r.measures[exam][measure] for r in records]
            print(f"{exam:14}{measure:22}" + "".join(f"{'-' if math.isnan(v) else format(v, '.3f'):>12}" for v in row))


if __name__ == "__main__":
    main()
