import builtins
import io
import os
import sys
import traceback

class _StreamCallback(io.TextIOBase):
    def __init__(self, handler):
        self._handler = handler

    def write(self, s):
        if s:
            self._handler.write(str(s))
        return len(s)

    def flush(self):
        pass

def execute_with_handler(code, work_dir, handler):
    old_out, old_err = sys.stdout, sys.stderr
    old_in = builtins.input
    stream = _StreamCallback(handler)
    sys.stdout = stream
    sys.stderr = stream

    def _custom_input(prompt=""):
        if prompt:
            handler.write(str(prompt))
        res = handler.read(str(prompt))
        if res is None:
            raise KeyboardInterrupt("Ввод отменён")
        return str(res)

    builtins.input = _custom_input
    try:
        if work_dir and os.path.isdir(work_dir):
            os.chdir(work_dir)
            if work_dir not in sys.path:
                sys.path.insert(0, work_dir)
        ns = {"__name__": "__main__", "__file__": "<blLauncher>"}
        compiled = compile(code, "<blLauncher>", "exec")
        exec(compiled, ns, ns)
    except SystemExit as e:
        if e.code not in (None, 0):
            handler.write(f"\n[Выход с кодом {e.code}]\n")
    except BaseException:
        handler.write("\n" + traceback.format_exc())
    finally:
        sys.stdout = old_out
        sys.stderr = old_err
        builtins.input = old_in
