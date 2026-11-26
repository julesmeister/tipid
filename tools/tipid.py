from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parent.parent


def banner(title):
    print()
    print('=' * 60)
    print(' TIPID ' + title)
    print('=' * 60)


def run(command):
    print()
    print('[RUN] ' + ' '.join(str(x) for x in command))
    result = subprocess.run(command, cwd=ROOT)
    if result.returncode != 0:
        raise SystemExit(result.returncode)


def doctor():
    banner('BACKEND DOCTOR')

    checks = [
        ('pom.xml', ROOT / 'pom.xml'),
        ('Maven wrapper', ROOT / 'mvnw.cmd'),
        ('Java source', ROOT / 'src' / 'main' / 'java'),
        ('Resources', ROOT / 'src' / 'main' / 'resources'),
        ('GraphQL schema', ROOT / 'src' / 'main' / 'resources' / 'graphql' / 'schema.graphqls'),
    ]

    healthy = True

    for name, path in checks:
        if path.exists():
            print('[OK]      ' + name)
        else:
            healthy = False
            print('[MISSING] ' + name)

    print()
    print('Project: ' + str(ROOT))
    print('Python:  ' + sys.version.split()[0])

    if not healthy:
        raise SystemExit(1)

    print()
    print('[SUCCESS] Backend project structure is healthy.')


def test():
    banner('BACKEND TESTS')
    run([str(ROOT / 'mvnw.cmd'), 'test'])
    print()
    print('[SUCCESS] Maven tests passed.')


def status():
    banner('BACKEND STATUS')
    if (ROOT / '.git').exists():
        run(['git', 'status', '--short'])
    else:
        print('[GIT] Repository not initialized.')


def help_text():
    banner('TERMINAL TOOL')
    print('Available commands:')
    print()
    print('  python tools\\tipid.py doctor')
    print('  python tools\\tipid.py test')
    print('  python tools\\tipid.py status')
    print()
    print('Auth and feature generators will be added next.')


def main():
    command = sys.argv[1].lower() if len(sys.argv) > 1 else 'help'

    commands = {
        'doctor': doctor,
        'test': test,
        'status': status,
        'help': help_text,
        '--help': help_text,
        '-h': help_text,
    }

    action = commands.get(command)

    if action is None:
        print('[ERROR] Unknown command: ' + command)
        help_text()
        raise SystemExit(2)

    action()


if __name__ == '__main__':
    main()
