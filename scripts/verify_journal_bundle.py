"""Check the offline keyboard in the final Play bundle without signing it."""
import hashlib
from pathlib import Path
import sys
from zipfile import ZipFile

from prepare_typing import ASSETS, MODEL_SHA


def verify_dictionary(package: ZipFile) -> None:
    tables = list((ASSETS / "Dictionary" / "louds").glob("*.louds"))
    if not tables:
        raise ValueError("Prepare the offline dictionary before checking the bundle")
    for table in tables:
        name = f"base/assets/typing/Dictionary/louds/{table.name}"
        if package.getinfo(name).file_size != table.stat().st_size:
            raise ValueError(f"Unexpected dictionary size for {table.name}")


def verify(bundle: Path) -> None:
    with ZipFile(bundle) as package:
        with package.open("base/assets/typing/model.gguf") as model:
            if hashlib.file_digest(model, "sha256").hexdigest() != MODEL_SHA:
                raise ValueError("Unexpected keyboard model")
        verify_dictionary(package)
        for abi in ("arm64-v8a", "x86_64"):
            for library in ("typing_jni", "AndroidTyping", "llama", "ggml"):
                name = f"base/lib/{abi}/lib{library}.so"
                if not package.getinfo(name).file_size:
                    raise ValueError(f"Empty native library {name}")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
    print("Verified Journal model, dictionary and native libraries")
