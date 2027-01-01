// SPDX-License-Identifier: GPL-3.0-or-later
package android.print;

/** There is nothing to print with. */
public final class PrintManager {
    PrintManager() {}

    public PrintJob print(String name, PrintDocumentAdapter document, PrintAttributes attributes) {
        petrel.Host.toast("There is no printer");
        document.onFinish();
        return new PrintJob();
    }

    public java.util.List<PrintJob> getPrintJobs() { return new java.util.ArrayList<>(); }
}
