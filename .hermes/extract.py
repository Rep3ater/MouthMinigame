import zipfile, os

base = "."
jar = os.path.join(base, ".hermes/desktop-attachments/requiem-2.0.0-beta.16.jar")
out = os.path.join(base, ".hermes/requiem-classes")

print("cwd:", os.getcwd())
print("jar exists:", os.path.exists(jar), os.path.getsize(jar) if os.path.exists(jar) else None)
z = zipfile.ZipFile(jar)
os.makedirs(out, exist_ok=True)
n = 0
for name in z.namelist():
    if name.endswith(".class") and (
        "potion" in name.lower()
        or "skin" in name.lower()
        or "CatSkin" in name
    ):
        dest = os.path.join(out, name)
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        with open(dest, "wb") as f:
            f.write(z.read(name))
        n += 1
print("extracted", n)