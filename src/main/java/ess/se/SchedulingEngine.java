package ess.se;

import ess.io.*;
import ess.ui.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SchedulingEngine
{

    private int slotLengthInMinutes;
    private int numberOfDays;
    private int slotsPerDay;
    private String firstSlot;


    Map<String, Integer> classrooms;
    Map<String, List<String>> courses;



    public SchedulingEngine(int numberOfDays, int slotLengthInMinutes, int slotsPerDay, String firstSlot,
                            Map<String, Integer> classrooms, Map<String, List<String>> courses)
    {
        this.numberOfDays = numberOfDays;
        this.slotLengthInMinutes = slotLengthInMinutes;
        this.slotsPerDay = slotsPerDay;
        this.firstSlot = firstSlot;
        this.classrooms = classrooms;
        this.courses = courses;
    }





}
