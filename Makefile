# QIWAM Data Pack automation (Windows: use tools/datapack/make.ps1)
PY ?= python

.PHONY: data validate eval manifest all
data:
	$(PY) tools/datapack/fetch_sources.py
	$(PY) tools/datapack/export_onnx.py --only e5tok,caloriek,food101
	$(PY) tools/datapack/build_pack.py
	$(PY) tools/datapack/write_manifest.py
	$(PY) tools/datapack/validate_pack.py
validate:
	$(PY) tools/datapack/validate_pack.py
eval:
	$(PY) tools/datapack/build_pack.py
	$(PY) tools/datapack/eval_pack.py
manifest:
	$(PY) tools/datapack/write_manifest.py
	$(PY) tools/datapack/validate_pack.py
all: data eval
