package com.timelapsedeon.boreholes.command;

/** Direct perimeter iteration in the original dx-major, dz-minor traversal order. */
final class RingTraversal {
    private RingTraversal() {}
    static int size(int ring) { return ring==0?1:8*ring; }
    static long offset(int ring,int index) {
        if(ring<0||index<0||index>=size(ring)) throw new IllegalArgumentException();
        if(ring==0) return 0;
        int side=2*ring+1,dx,dz;
        if(index<side){dx=-ring;dz=index-ring;}
        else if(index<side+2*(2*ring-1)){
            int i=index-side;dx=-ring+1+i/2;dz=(i&1)==0?-ring:ring;
        } else {dx=ring;dz=index-(side+2*(2*ring-1))-ring;}
        return ((long)dx<<32)|(dz&0xffffffffL);
    }
}
