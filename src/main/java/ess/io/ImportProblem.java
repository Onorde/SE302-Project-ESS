package ess.io;

public class ImportProblem {

    private String fileName;
    private int line;
    private String message;

    public ImportProblem(String fileName, int line, String message) {
        this.fileName = fileName;
        this.line = line;
        this.message = message;
    }

    public String getFileName() {
        return fileName;
    }

    public int getLine() {
        return line;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        if (line > 0) {
            return fileName + ", line " + line + ": " + message;
        }
        return fileName + ": " + message;
    }
}
