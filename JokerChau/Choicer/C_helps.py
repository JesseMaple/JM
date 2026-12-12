def _c_help(a_type=True, a_read=True, a_mode=True, a_try=True, a_help=True):
    print("Welcome to use Choicer:")
    if a_type:
        print(_c_help_type())
    if a_read:
        print(_c_help_read())
    if a_mode:
        print(_c_help_mode())
    if a_try:
        print(_c_help_try())
    if a_help:
        print(_c_help_help())
    print("Explain:<> means choose one, [] means you can choose nothing")


def _c_help_type():
    return "type <line/csv/...>                             --choose a file type"


def _c_help_read():
    return "read [together] <file_name...>                  --read"


def _c_help_mode():
    return "mode <choose_one/choose_one_&_remove/...>       --choose choice"

def _c_help_try():
    return "try                                             --try extraction once "


def _c_help_help():
    return "help <type/read/mode/help>                      --help"


def _c_help_exit():
    return "quit                                            --exit the program"


def b_help(cmds: list[str]):
    match cmds:
        case ["help"]:
            _c_help()
        case ["help", "type"]:
            print(_c_help_type())
        case ["help", "read"]:
            print(_c_help_read())
        case ["help", "mode"]:
            print(_c_help_mode())
        case ["help", "try"]:
            print(_c_help_try())
        case ["help", "help"]:
            print(_c_help_help())
        case _:
            print("Unknown help")