# tCommand

Talend component that runs a program or script of the operating system and passes its output, line by line, as rows of a flow while the process is still running. It detects failures by the exit code, by a maximum runtime and by an error text in the output. It replaces `tSystem`.

> **Applies to:** component version 1.7 (`pom.xml`), code state December 2026.

## Contents

1. [How it works](#how-it-works)
2. [Installation](#installation)
3. [Quick start](#quick-start)
4. [Basic settings](#basic-settings)
5. [Advanced settings](#advanced-settings)
6. [Command line rules](#command-line-rules)
7. [Output flows and schema](#output-flows-and-schema)
8. [Error handling](#error-handling)
9. [Return values](#return-values)
10. [Scenarios](#scenarios)
11. [Known limitations](#known-limitations)
12. [Troubleshooting](#troubleshooting)

## How it works

1. The component builds the command line, sets the work directory and the environment variables and starts the process asynchronously (library [Apache Commons Exec](https://commons.apache.org/proper/commons-exec/)). No shell is involved (see [Command line rules](#command-line-rules)).
2. Two threads read the standard output and the error output of the process. Every line is passed on at once:
   - Output mode **to outgoing flows**: as a row of the flow *Standard Output* or *Error Output*. The components after `tCommand` process each line while the process is still running.
   - Output mode **to global variable**: the lines are collected and set as text in the return values `OUTPUT` and `ERROROUTPUT` at the end.
3. After the last line the component waits for the end of the process, sets the [return values](#return-values) and, with *Die On Error*, throws an exception if the process failed (see [Error handling](#error-handling)).

The component is a start component (it needs no input flow). It can be the target of an *Iterate* connection, for example from `tFlowToIterate`, to run one command per row.

## Installation

- Since version 1.7 the component is built for **Java 17**. It needs a Talend Studio and a job runtime with Java 17 (Talend 8 or [Talaxie](https://talaxie.github.io/)).
- Download the component from the [Releases](https://github.com/jlolling/talendcomp_tCommand/releases) of the project, or build it with `mvn install` (folder `target/components/tCommand`).
- Copy the folder `tCommand` into the user component folder of your Studio.
- The component is in the palette under **System**.

## Quick start

1. Place a `tCommand` and a `tLogRow` in the job.
2. Keep **Use Single Command** and set **Command:** `"ls -l"` (Linux, macOS) or `"cmd /c dir"` (Windows).
3. Connect `tCommand` with `tLogRow`: right click on `tCommand` > *Row* > *Standard Ouput* (the menu entry has this spelling).
4. Run the job: `tLogRow` prints one row per output line, in the column `outputline`.

## Basic settings

The column *Input* names the kind of field:

| Input | Meaning |
|---|---|
| **Java code** (type) | Text field. The content is put into the generated job code as a Java expression of the given type: text in double quotes (`"ls"`), numbers without (`60`). Context variables, `globalMap` values and method calls are possible (`context.script_dir + "/run.sh"`). Backslashes and double quotes inside a Java string must be escaped: `"C:\\temp"`, `"\"a b\""`. |
| **Check box** / **Radio button** | On or off. Fixed when the job code is generated. |
| **List** | A choice of fixed values. Fixed when the job code is generated. |
| **Table** | Rows of Java code expressions. Rows with an empty field are skipped. |

| Setting (UI label) | Internal name | Input | Required | Default | Description |
|---|---|---|---|---|---|
| Use Work Directory | `ROOTDIR` | Check box | | off | On: the process runs in *Work Directory*. Off: the process runs in the working directory of the job process (`user.dir`). |
| Work Directory | `DIRECTORY` | Java code (String, directory) | | `"__COMP_DEFAULT_FILE_DIR__"` | Only with *Use Work Directory*: the working directory of the process. A directory that does not exist is **created**. Relative paths in the command refer to this directory. |
| Use Single Command | `USE_SINGLE_COMMAND` | Radio button | | on | The command is one text, split into program and arguments at spaces; quotes keep an argument with spaces together. See [Command line rules](#command-line-rules). |
| Command | `COMMAND` | Java code (String) | yes | `"cmd /c echo HELLO"` | Only with *Use Single Command*: the command line, for example `"ls -l /tmp"` or `"sh -c 'ls /data \| wc -l'"`. |
| Use Array Command | `USE_ARRAY_COMMAND` | Radio button | | off | The program and every argument are separate rows of a table. Best for arguments built from variables (paths, context values), because they need no quoting. |
| Command (table, column *value*) | `ARRAY_COMMAND` (`VALUE`) | Table of Java code (any type) | yes | – | Only with *Use Array Command*: the first row is the program, every further row is **one** argument, passed unchanged (no splitting, no quoting needed). Values of any type are converted with `String.valueOf`; a `null` value is skipped. |
| Max Runtime (in s) of the Process | `MAX_RUNTIME` | Java code (Integer) | | empty | Maximum runtime in seconds. After this time the process is killed (`KILLED` = true, the process counts as failed). Empty or `0`: no limit. |
| Expected exit code for success | `OK_EXIT_CODE` | Java code (Integer) | | `0` | The exit code of a successful run. Only one value. Empty means `0`. |
| Output | `OUTPUT` | List | | to outgoing flows | `NORMAL_OUTPUT` (*to outgoing flows*): every line is a row of the flows. `RETRIEVE_OUTPUT` (*to global variable*): the flows get **no rows**; the whole output is in the return values `OUTPUT` and `ERROROUTPUT`. |
| Send error output as standard output | `SEND_ERR_TO_STD_OUT` | Check box | | off | The lines of the error output go to the standard output: into the flow *Standard Output*, into `OUTPUT`, to `System.out` and as info into the log. The flow *Error Output* stays empty. Like `2>&1` in a shell. |
| Send output also to console | `SEND_TO_CONSOLE` | Check box | | off | Writes every line additionally to `System.out` (standard output) or `System.err` (error output) of the job. |
| Send output to Log | `SEND_TO_LOG` | Check box | | off | Writes every line additionally into the log4j logger of the job: standard output as `INFO`, error output as `ERROR` (as `INFO` with *Send error output as standard output*). |
| Schema standard output | `SCHEMA_STDOUT` | Schema (read only) | | `outputline` | Schema of the flow *Standard Output*. See [Output flows and schema](#output-flows-and-schema). |
| Schema error output | `SCHEMA_ERROUT` | Schema (read only) | | `outputline` | Schema of the flow *Error Output*. |
| Environment variables (columns *name*, *value*) | `PARAMS` (`NAME`, `VALUE`) | Table of Java code (name: String, value: any type) | | – | Additional environment variables of the process, for example name `"LANGUAGE"`, value `"DE"`. The process gets all environment variables of the job process; these rows add or replace variables. Values are converted to text: numbers and booleans with `String.valueOf`, `Date` as `yyyy-MM-dd`. |
| Die On Error | `DIE_ON_ERROR` | Check box | | on | On: the job fails with an exception if the process failed (see [Error handling](#error-handling)). Off: the job continues; check `SUCCESSFUL` yourself. |

## Advanced settings

| Setting (UI label) | Internal name | Input | Default | Description |
|---|---|---|---|---|
| Output content to detect errors | `ERROR_DETECTION_STRING` | Java code (String) | `"Exception"` | If any line of the standard **or** error output contains this text (case sensitive, leading and trailing spaces of the setting are removed), the process counts as failed, even with the expected exit code. Empty (`""`, only spaces or no value): no detection (up to version 1.6 `""` matched every line, so every process with output failed). **Note:** with the default, a command that prints the word `Exception` fails although it ends with exit code 0. Set it to `""` if the output may contain this word, or to a more specific text (for example `"ERROR:"`). |

## Command line rules

`tCommand` starts the program directly, **without a shell** (no `sh`, `bash`, `cmd`). Therefore these shell features do not work in the command itself:

| Shell feature | Example | Without shell |
|---|---|---|
| Pipes, redirects, `&&`, `;` | `ls \| wc -l`, `> out.txt` | `\|`, `>` are passed as normal arguments |
| Variables | `$HOME`, `%TEMP%` | passed unchanged as text |
| Wildcards | `*.csv` | passed unchanged; the program gets the text `*.csv` |
| Built-in commands | `cd`, `echo` (Windows), `dir`, `set` | not found as program |

Use Java instead where possible (`context.home` instead of `$HOME`, `System.getenv("HOME")`), or call a shell explicitly (see below).

### Single command

The text is split at white space into program and arguments. Text in double quotes (`"a b"`) or single quotes (`'a b'`) is one argument; the quotes are removed and the argument is passed unchanged. Inside the Java string, double quotes must be escaped: `"sh -c \"ls | wc -l\""`; single quotes are easier to write: `"sh -c 'ls | wc -l'"`.

| Command (Java expression) | Program and arguments |
|---|---|
| `"ls -l /tmp"` | `ls`, `-l`, `/tmp` |
| `"ls '/data/my files'"` | `ls`, `/data/my files` |
| `"sh -c 'ls /data/*.csv \| wc -l'"` | `sh`, `-c`, `ls /data/*.csv \| wc -l` |
| `"cmd /c dir C:\\temp"` | `cmd`, `/c`, `dir`, `C:\temp` |
| `"echo \"it's\""` | `echo`, `it's` |

- A quote character of the other kind inside quotes is a normal character. There is no escaping with backslash, a backslash is a normal character (Windows paths).
- An empty pair of quotes (`""`, `''`) is an empty argument.
- Unbalanced quotes stop the job with `Unbalanced quotes in command: ...`.
- If an argument comes from a variable that may contain spaces or quotes, use *Array Command*; in a single command the value would be split.

Up to version 1.6 the arguments with spaces were passed with double quotes around them. On Linux and macOS this broke them (`sh -c "..."` failed with exit code 127, paths with spaces were not found).

### Array command

Each table row is exactly one argument and is passed unchanged. Spaces, quotes and special characters need no escaping (apart from the Java string escaping `\\` and `\"`).

| Task | Rows of the table *Command* |
|---|---|
| Program with arguments | `"rsync"`, `"-r"`, `"-v"`, `context.source_folder`, `context.target_folder` |
| Path with spaces | `"ls"`, `"-l"`, `"/data/my files"` |
| Shell command on Linux/macOS (pipes, wildcards, variables) | `"sh"`, `"-c"`, `"ls /data/*.csv \| wc -l"` |
| Shell script | `"/bin/bash"`, `context.script_dir + "/load.sh"`, `context.load_date` |
| Shell command on Windows | `"cmd"`, `"/c"`, `"dir C:\\temp\\*.csv"` |
| PowerShell | `"powershell"`, `"-NoProfile"`, `"-Command"`, `"Get-ChildItem C:\\temp"` |

With `sh -c` / `cmd /c` the exit code of the process is the exit code of the shell, normally that of the last command.

The program is searched in the `PATH` of the job process. If it is not in the `PATH`, give the full path (`"/usr/local/bin/myprog"`). For a script in the work directory, call it through the shell (`"sh"`, `"script.sh"`) or give its absolute path.

The component jar contains the helper `de.jlo.talendcomp.command.Utils.getNativeFilePath(String path)`, which converts the path separators to those of the current operating system (`/` or `\`). It can be used in the expressions of the command.

## Output flows and schema

The component has two optional output flows, each at most once:

| Connector | Menu entry (right click > *Row*) | Content |
|---|---|---|
| `STD_OUT` | *Standard Ouput* | Lines of the standard output (and of the error output with *Send error output as standard output*). |
| `ERR_OUT` | *Error Output* | Lines of the error output. |

Both schemas are fixed and read only: one column `outputline` (`String`) with the line without the line break. The length 255 is only a schema value; longer lines are passed completely. Process further fields with `tMap`, `tExtractDelimitedFields`, `tExtractRegexFields` and similar components.

- Rows are passed on while the process runs. A long running command therefore delivers its first rows immediately.
- The order of the lines within one flow is the order of the output. Between the two flows the order is not exact, because both outputs are read by separate threads. If the order matters, switch on *Send error output as standard output*.
- In mode *to global variable* the flows get no rows; they may still be connected.
- The text is read with the default encoding of the job JVM (`file.encoding`). If the program writes another encoding, start the job with the matching `-Dfile.encoding=...` or let the program write UTF-8.
- The process gets no input: its standard input is closed at start. A program that reads from it gets end of file at once (for example `cat` without file ends immediately, `read` in a shell script fails). Up to version 1.6 the standard input stayed open, and such a program waited until *Max Runtime* killed it.

## Error handling

The process counts as **successful** (`SUCCESSFUL` = true) only if all three conditions are met:

1. the exit code equals *Expected exit code for success*,
2. the process was not killed because of *Max Runtime*,
3. no output line contains the text of *Output content to detect errors*.

Lines of the error output alone do **not** make the process fail; many programs write progress or warnings there.

| Situation | *Die On Error* on | *Die On Error* off |
|---|---|---|
| Exit code differs | Exception `Process failed with exit code: <code>` | `SUCCESSFUL` = false |
| Killed after *Max Runtime* | Exception `Process was killed. Exit code: <code>` | `SUCCESSFUL` = false, `KILLED` = true |
| Error text found in the output | Exception `Process failed because the output contains the error text "<text>":` followed by `ERROR_MESSAGE` in the next lines | `SUCCESSFUL` = false, `ERROR_MESSAGE` set |
| Program not found, process cannot start, no command | Exception `Start of process: [...] failed: ...` or `No command was set!` | **also an exception** |

The return values are set before the exception is thrown, so `EXIT_VALUE`, `ERROR_MESSAGE` and so on can be read in an `OnSubjobError` / `OnComponentError` branch or in `tLogCatcher`. All rows were already passed to the flows when the exception comes.

Typical use with *Die On Error* off: an `OnSubjobOk` or *Run if* connection with the condition `((Boolean) globalMap.get("tCommand_1_SUCCESSFUL"))` or `!((Boolean) globalMap.get("tCommand_1_SUCCESSFUL"))`.

## Return values

| Name | Type | Available | Description |
|---|---|---|---|
| `EXIT_VALUE` | Integer | after | Exit code of the process. A killed process has the exit code of the kill signal (Linux/macOS: `143`). |
| `SUCCESSFUL` | Boolean | after | `true` if the process was successful (see [Error handling](#error-handling)). Up to version 1.6 the Studio outline showed the type Integer, but the value was always a `Boolean`. |
| `KILLED` | Boolean | after | `true` if the process was killed because of *Max Runtime*. |
| `ERROR_MESSAGE` | String | after | With error text detection: the first line that contains the error text and the following lines of the **same** output (standard or error output; with *Send error output as standard output* both count as one), at most 20 lines, separated by `\n`. More lines are shown as a last line `...`. Typically the exception and its stack trace. Otherwise the message of a start or read error, or `null`. |
| `STDOUT_NB_LINE` | Integer | after | Number of rows sent into the flow *Standard Output*. `0` if the flow is not connected or in mode *to global variable*. |
| `ERROUT_NB_LINE` | Integer | after | Number of rows sent into the flow *Error Output*. `0` if the flow is not connected, in mode *to global variable* or with *Send error output as standard output*. |
| `OUTPUT` | String | after | Only in mode *to global variable*: the complete standard output, every line ending with `\n`. `null` if there was no output. |
| `ERROROUTPUT` | String | after | Only in mode *to global variable*: the complete error output, every line ending with `\n`. `null` if there was no output or with *Send error output as standard output*. |

Read them with `((Integer) globalMap.get("tCommand_1_EXIT_VALUE"))`, `((Boolean) globalMap.get("tCommand_1_SUCCESSFUL"))`, `((String) globalMap.get("tCommand_1_OUTPUT"))`.

## Scenarios

### Show the output of a command

`ls` runs in a fixed work directory with an additional environment variable, killed after 5 seconds. The error output is sent into the standard output, `tLogRow` prints all lines.

![Single command with tLogRow](tCommand_single_commandline.png)

### Copy files with rsync and evaluate the output

`rsync` with arguments from context variables (*Use Array Command*, one argument per row). The output is passed to a `tMap`, which writes all lines to a log output and, filtered, the names of the transferred files to a second output.

![Array command with rsync and tMap](tCommand_real_job_design.png)

### Take the output as one text

Output **to global variable**, no flow. In the next subjob (`OnSubjobOk`) a `tJava` or another component uses `((String) globalMap.get("tCommand_1_OUTPUT"))`, for example to send it by mail. Suited for short outputs: the whole text is kept in memory.

### Run a command per row

`tFileList` or a database input > `tFlowToIterate` > *Iterate* > `tCommand`. The command uses the values of the current row, for example the array command rows `"gzip"`, `((String) globalMap.get("tFileList_1_CURRENT_FILEPATH"))`.

### Continue the job on errors

*Die On Error* off. A *Run if* connection after the subjob with `!((Boolean) globalMap.get("tCommand_1_SUCCESSFUL"))` leads to error handling (for example a mail with `tCommand_1_EXIT_VALUE` and `tCommand_1_ERROR_MESSAGE`).

## Known limitations

- No shell, see [Command line rules](#command-line-rules). Shell features need `sh -c` or `cmd /c`.
- Only one exit code counts as success.
- The process cannot get input (standard input is closed). Give input as argument, file or environment variable, or with `sh -c 'myprog < input.txt'`.
- *Max Runtime* kills the started process. Processes started by it (for example by a shell script) may keep running.
- In mode *to global variable* the whole output is kept in memory.
- The output encoding is the default encoding of the job JVM.
- *Send output to Log* and the log line with the exit code use the log4j logger of the job (`log`), which exists if log4j is enabled in the project settings (default).

## Troubleshooting

| Message or effect | Cause and solution |
|---|---|
| `Start of process: [<program>] failed: Execution failed (Exit value: -559038737)` | The program was not found (not in the `PATH`, wrong path) or cannot be executed (no execute permission). Give the full path, check the permissions, or call it through `sh` / `cmd /c`. |
| `No command was set!` | *Use Array Command* with an empty table or only `null` values. |
| `single line command cannot be null or empty` | The *Command* expression is empty or `null`, for example an unset context variable. |
| `Process failed because the output contains the error text "..."` although the command worked | The output contains the text of *Output content to detect errors* (default `"Exception"`); the lines after the message show where. Set the advanced setting to `""` or to a more specific text. |
| Every command fails with `error output detected` (version up to 1.6) | *Output content to detect errors* is `""`. Up to 1.6 an empty text matched every line; update to 1.7 or remove the value. |
| `Process failed with exit code: <code>` | The program ended with an exit code other than *Expected exit code for success*. Check the error output (connect *Error Output* or switch on *Send output also to console*). |
| `Unbalanced quotes in command: ...` | A quote in the *Single Command* is not closed, often because a variable value contains a quote. Use *Use Array Command*. |
| `sh: <command>: command not found`, exit code 127, with `sh -c` | Component version up to 1.6 with *Single Command*: the argument got quotes around it. Update to 1.7 or use *Use Array Command* with the rows `"sh"`, `"-c"`, `"<command>"`. |
| `No such file or directory` for a path with spaces | Version up to 1.6 (see above), or in *Single Command* the path is not in quotes, or it comes from a variable and was split. Use *Use Array Command*. |
| The job hangs until *Max Runtime* (or forever) | Version up to 1.6: the program waits for input from the standard input (for example `cat` without file). Since 1.7 the standard input is closed. If it still hangs, the program waits for something else (a terminal, a network resource); set *Max Runtime*. |
| The program fails with an error like `end of file`, `no input` or a failed password prompt | It reads from the standard input, which is closed. Give the input as argument or file (`sh -c 'myprog < input.txt'`) or use the non-interactive options of the program. |
| `Process was killed. Exit code: 143` | *Max Runtime* was reached. Increase it or leave it empty. |
| `ClassCastException` when reading `SUCCESSFUL` | It is a `Boolean`, not an `Integer`: `((Boolean) globalMap.get("tCommand_1_SUCCESSFUL"))`. |
| High CPU load while a command runs (version up to 1.6) | The component waited for new lines without pause. Since version 1.7 it waits without using CPU. |
| No rows in the flows | Output is set to *to global variable*, or the lines went to the other flow (*Send error output as standard output*). |
| Wrong characters (umlauts) in `outputline` | Different encoding of the program and the job JVM, see [Output flows and schema](#output-flows-and-schema). |
| `\|`, `>`, `*`, `$VAR` have no effect | No shell, see [Command line rules](#command-line-rules). |
