"""Smoke-test the installed build; uses only the named test emulator."""
import re, subprocess, time, xml.etree.ElementTree as ET
from pathlib import Path
adb=str(Path.home()/"Library/Android/sdk/platform-tools/adb")
def cmd(*a):
    return subprocess.check_output([adb, "-s", "emulator-5554", *a],text=True)
def shell(*a): return cmd("shell",*a)
def tree():
    shell("uiautomator","dump","/sdcard/stardive-ui.xml")
    return ET.fromstring(shell("cat","/sdcard/stardive-ui.xml")).iter("node")
def select(s,field="text"):
    for attempt in range(4):
        nodes=[n for n in tree() if n.attrib.get(field)==s]
        if nodes: return nodes[0]
        time.sleep(1)
    raise AssertionError(s)
def tap(node):
    x,y,X,Y=map(int,re.findall(r"\d+",node.attrib["bounds"]))
    shell("input","tap",str((x+X)//2),str((y+Y)//2))
def type_on_fresh_launch(text):
    shell("am","force-stop","io.stardive.android")
    shell("am","start","-W","-f","0x10008000","-n","io.stardive.android/.MainActivity")
    time.sleep(2)
    tap(select("android.widget.EditText","class"))
    shell("input","text",text.replace(" ","%s"))
    shell("input","keyevent","4")
    tap(select("Preview"))
type_on_fresh_launch("calculate 5 times 5")
assert select("Calculate: 5*5") is not None
tap(select("Run approved action"))
assert select("Result: 25") is not None
type_on_fresh_launch("open settings")
assert select("Open Android Settings.") is not None
tap(select("Run approved action"))
assert "com.android.settings" in shell("dumpsys","activity","activities").split("topResumedActivity")[-1].splitlines()[0]
type_on_fresh_launch("delete photos")
assert select("NO ACTION") is not None
assert select("Run approved action").attrib["enabled"]=="false"
tap(select("Stop / Clear action"))
assert select("STOPPED") is not None
print("Emulator smoke passed: preview → 25, approved Android Settings launch, unsupported action blocked, stop.")
