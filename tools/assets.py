"""Verify reviewed assets and build a local discussion bundle. Requires Python 3.10+."""
from __future__ import annotations
import argparse
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import re
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
VERSION = "v1.0"
MANIFEST = "11-资产/manifest.json"
BINARY = (".png", ".jpg", ".webp", ".docx", ".pdf")
PRIVATE = re.compile(r"(?i)(^|/)(?:download|runtime|private|outputs|submission|\.local|\.env[^/]*|node_modules|target|\.git|个人定稿|私人记录)(?:/|$)|\.(?:pem|key|dpapi|pfx|zip|docx|pdf|db|bak|zstd|jsonl|log|jar|class|pid|rar|7z)$")
SECRET = re.compile(rb"(?i)(?:oc_sk_|sk-(?:proj-)?|AKIA|gh[pousr]_|github_pat_|xox[baprs]-)[a-z0-9_-]{15,}|-{5}BEGIN [A-Z ]*PRIVATE KEY-{5}|(?:bearer|basic)\s+[a-z0-9_.=-]{24,}|\b[a-z]:[\\/](?:Users|TMP|temp|cache|SSoftwareFiles|Projects|Windows)[\\/]|[/]home[/][^/ ]+[/]")
LAYERS = {"07-代码/":"code","tools/":"code","06-契约/":"oas","04-图谱/":"graph",
          "10-技能/":"skills","11-资产/prompts/":"prompts"}


def require(ok, reason):
    if not ok:
        sys.exit(reason)


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT)


def label(name):
    return next((v for k,v in LAYERS.items() if name.startswith(k)), "support")


def digest(blob):
    return hashlib.sha256(blob).hexdigest()


def data(name, private=False):
    rel = PurePosixPath(name)
    require(name and not rel.is_absolute() and ".." not in rel.parts and "\\" not in name
            and ":" not in name and str(rel)==name, "invalid path")
    path = ROOT/name
    require(path.is_file() and not path.is_symlink() and path.resolve().is_relative_to(ROOT),
            f"missing or linked asset {name}")
    require(private or not PRIVATE.search(name), f"private asset rejected {name}")
    contents = path.read_bytes()
    if not name.endswith(BINARY):
        contents = contents.decode("utf8").replace("\r\n","\n").encode()
    require(not SECRET.search(contents), f"review possible secret or absolute local path in {name}")
    if name.endswith(".docx"):
        with zipfile.ZipFile(io.BytesIO(contents)) as z:
            require(z.testzip() is None and not any(SECRET.search(z.read(k)) for k in z.namelist()),
                    "invalid or sensitive Word document")
    return contents


def names():
    if (ROOT/".git").exists():
        return sorted(n for n in git("ls-files","-z").decode().split("\0") if n and n!=MANIFEST)
    return [entry["path"] for entry in json.loads((ROOT/MANIFEST).read_text("utf8"))["files"]]


def describe(files):
    return {"version":VERSION, "encoding":"UTF-8 text with LF, binary as stored",
            "files":[dict(path=n, layer=label(n), sha256=digest(b), bytes=len(b)) for n,b in sorted(files.items())]}


def encode(obj):
    return (json.dumps(obj,ensure_ascii=False,indent=2)+"\n").encode()


def assemble(files):
    require((ROOT/".git").exists() and not git("status","--porcelain","--untracked-files=no").strip(),
            "commit the reviewed project before making a local bundle")
    files[MANIFEST]=data(MANIFEST)
    for local,archived in [
        ("论文版本/讨论稿-v1.md","12-论文/历史/讨论稿-v1.md"),
        ("进销存论文-讨论稿-v2.docx","12-论文/进销存论文-讨论稿-v2.docx"),
        ("进销存论文-讨论稿-v2.pdf","12-论文/进销存论文-讨论稿-v2.pdf"),
        ("架构决策记录.docx","02-决策/架构决策记录.docx"),
        ("架构决策记录.pdf","02-决策/架构决策记录.pdf"),
    ]:
        files[archived]=data("outputs/"+local,private=True)
    history=git("log","--date=short","--pretty=format:%h %ad %s","HEAD").decode()
    head=git("rev-parse","HEAD").decode().strip()
    require(not SECRET.search(history.encode()), "sensitive history")
    files["13-过程/Git版本记录.txt"]=(VERSION+" 工程基线\nHEAD "+head+"\n"+history+"\n").encode()
    files["提交前须知.txt"]=("这是仅供本机复核的讨论包。请本人完成两项架构仲裁、图谱人工审核、同伴互评、自评和论文重写。\n"
        "再检查封面、文件名、论文两个格式和所有校验。不得将本包直接提交或公开。\n").encode()
    files["11-资产/bundle.json"]=encode(describe(files))
    prefix="JMUZyuLunaGoods_预交付/"
    buffer=io.BytesIO()
    with zipfile.ZipFile(buffer,"w",zipfile.ZIP_DEFLATED,compresslevel=7) as z:
        for name,raw in sorted(files.items()):
            z.writestr(prefix+name,raw)
    with zipfile.ZipFile(buffer) as z:
        require(z.testzip() is None and len(z.namelist())==len(files) and
                all(z.read(prefix+n)==b for n,b in files.items()), "zip integrity failure")
    target=ROOT/"outputs"/f"JMUZyuLunaGoods_预交付-{head[:7]}.zip"
    require(not target.is_symlink() and target.parent.resolve().is_relative_to(ROOT), "invalid output directory")
    if target.exists():
        sys.exit("bundle exists, keep the existing archive or move it before rebuilding")
    with target.open("xb") as out:
        out.write(buffer.getvalue())
    print(target.name,len(files),"entries",digest(buffer.getvalue()))


def main():
    parser=argparse.ArgumentParser()
    group=parser.add_mutually_exclusive_group()
    group.add_argument("--write",action="store_true")
    group.add_argument("--bundle",action="store_true")
    args=parser.parse_args()
    files = {n:data(n) for n in names()}
    require(set(LAYERS.values()) <= {label(n) for n in files}, "missing asset layer")
    expected=encode(describe(files))
    if args.write:
        require((ROOT/".git").exists(), "refresh only from a Git checkout")
        (ROOT/MANIFEST).write_bytes(expected)
    else:
        require(data(MANIFEST)==expected, "asset manifest mismatch, review changes and run tools/assets.py --write")
    print(VERSION, len(files), "project assets match")
    if args.bundle:
        assemble(files)


if __name__=="__main__":
    main()
