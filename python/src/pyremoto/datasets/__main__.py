"""``python -m pyremoto.datasets DATASETS_FOLDER``: writes ``registry.json`` from the records of
``datasets/`` (see ``pyremoto.datasets.registry``)."""

import sys

from .registry import _main

if __name__ == "__main__":
    sys.exit(_main(sys.argv[1:]))
