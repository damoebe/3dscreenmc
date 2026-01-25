package me.damoebe.threedscreenmc;

import java.util.List;

/*
* Used as a container class for yaw and pitch
* */
public class Rotation{
    private float yaw;
    private float pitch;

    public Rotation(float yaw, float pitch){
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public float getYaw(){
        return this.yaw;
    }
    public float getPitch(){
        return this.pitch;
    }

    public static Rotation getAverageRotation(List<Rotation> rotationList){
        float yaw = 0;
        float pitch = 0;
        for (Rotation rotation : rotationList){
            yaw += rotation.getYaw();
            pitch += rotation.getPitch();
        }
        return new Rotation(yaw/rotationList.size(), pitch/rotationList.size());
    }

    public Rotation add(Rotation rotation){
        return new Rotation(this.yaw + rotation.getYaw(), this.pitch + rotation.getPitch());
    }
    @Override
    public String toString(){
        return yaw + " " + pitch;
    }
}
