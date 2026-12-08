package com.repairloop.domain;

import java.util.List;

/**
 * Repair categories. Doubles as technician skill and spare-part category.
 *
 * @param partBased     false for repairs that need no physical part
 * @param standardHours typical bench time used by the cost estimator
 * @param problem       plain-language description of the likely fault
 * @param nextSteps     what the customer should do next
 */
public enum RepairCategory {
    SCREEN("Screen / display", true, 1.5, "Damaged display panel, digitizer or display cable",
            List.of("Back up your data while the screen is still readable", "Avoid pressing on the cracked area",
                    "Compare a compatible replacement screen below")),
    BATTERY("Battery", true, 1.0, "Worn-out or failing battery cell",
            List.of("Stop using the device if the battery is swollen or very hot",
                    "Check battery health in the device settings if available",
                    "A battery swap is usually quick and inexpensive")),
    KEYBOARD("Keyboard", true, 1.5, "Faulty keyboard membrane, keys or keyboard ribbon cable",
            List.of("Use an external keyboard in the meantime", "Note which keys fail; it helps the technician",
                    "Keyboard replacement is a common, low-risk repair")),
    CHARGING_PORT("Charging port", true, 1.5, "Loose, dirty or damaged charging port",
            List.of("Try a different cable and charger first", "Gently clear lint from the port with a wooden toothpick",
                    "If it still fails, the port or its board needs replacing")),
    MOTHERBOARD("Motherboard / logic board", true, 3.0, "Board-level fault (power circuit, chip or connector)",
            List.of("Back up your data if the device still turns on",
                    "Board repair is specialised: choose a technician with this skill",
                    "Check the repair-vs-replace analysis, as board repairs can be costly")),
    COOLING_FAN("Cooling fan / thermal", true, 1.5, "Clogged or failing fan, or dried thermal paste",
            List.of("Use the device on a hard, flat surface", "Avoid heavy workloads until it is serviced",
                    "Cleaning and re-pasting often fixes overheating")),
    STORAGE("Storage (SSD / HDD)", true, 1.5, "Failing SSD or hard disk",
            List.of("Back up your files immediately if the device still starts",
                    "Avoid repeated restarts, which can worsen a failing drive",
                    "Ask the technician about data recovery")),
    MEMORY("Memory (RAM)", true, 0.5, "Faulty or loose RAM module",
            List.of("Note any error beeps or blue-screen codes", "RAM replacement is quick if the slot is accessible")),
    SPEAKER("Speaker / audio", true, 1.0, "Blocked or damaged speaker or audio circuit",
            List.of("Check volume, mute and Bluetooth settings first", "Clean the speaker grille gently")),
    CAMERA("Camera", true, 1.0, "Damaged camera module or lens",
            List.of("Clean the lens and restart the device", "Check whether the front and rear cameras both fail")),
    POWER_SUPPLY("Power supply / adapter", true, 1.0, "Faulty power board, adapter or power cable",
            List.of("Try another socket and power cable", "Unplug the device if you notice burning smells or sparks")),
    COMPRESSOR("Compressor / gas", true, 4.0, "Compressor fault or refrigerant gas leak",
            List.of("Keep doors closed to preserve cooling", "Move perishable food elsewhere",
                    "Gas refilling and compressor work need a certified technician")),
    MOTOR("Motor / drum", true, 3.0, "Worn motor, belt or drum bearings",
            List.of("Do not overload the machine", "Stop using it if you hear grinding or smell burning")),
    SOFTWARE("Software / OS", false, 1.5, "Operating system or software problem",
            List.of("Back up your data", "Install pending updates and restart",
                    "A technician can reinstall the operating system if needed")),
    WATER_DAMAGE("Liquid damage treatment", false, 2.5, "Liquid has reached internal components",
            List.of("Power the device off immediately and do not charge it",
                    "Do not use rice or a hair dryer; bring it in as soon as possible",
                    "Fast cleaning greatly improves the chance of recovery")),
    GENERAL_INSPECTION("General inspection", false, 1.0, "Cause unclear from the symptoms given",
            List.of("A technician will inspect the device to find the cause",
                    "Add more symptoms or details to improve the diagnosis"));

    private final String label;
    private final boolean partBased;
    private final double standardHours;
    private final String problem;
    private final List<String> nextSteps;

    RepairCategory(String label, boolean partBased, double standardHours, String problem, List<String> nextSteps) {
        this.label = label;
        this.partBased = partBased;
        this.standardHours = standardHours;
        this.problem = problem;
        this.nextSteps = nextSteps;
    }

    public String getLabel() { return label; }
    public boolean isPartBased() { return partBased; }
    public double getStandardHours() { return standardHours; }
    public String getProblem() { return problem; }
    public List<String> getNextSteps() { return nextSteps; }
}
