package com.timelapsedeon.boreholes.worldgen.terrain;

/** Temporary metadata confined to a single chunk's decoration invocation. */
public interface DeformationAccess {
    DeformationRecord boreholes$deformation();
    void boreholes$deformation(DeformationRecord record);
}
