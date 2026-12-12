import C_helps
import C_modes
import C_reads
import C_trys
import C_types


def main():
    C_helps.b_help(["help"])
    options: list[str] | None = None
    while True:
        user_input = input().split()
        match user_input:
            case []:
                pass
            case ["type", *_]:
                C_types.b_type(user_input)
            case ["read", *_]:
                options = C_reads.b_read(user_input)
            case ["mode", *_]:
                C_modes.b_mode(user_input)
            case ["try", *_]:
                C_trys.b_try(user_input, options)
            case ["help", *_]:
                C_helps.b_help(user_input)
            case ["quit"]:
                break
            case _:
                print("Unknown command")


if __name__ == "__main__":
    main()
