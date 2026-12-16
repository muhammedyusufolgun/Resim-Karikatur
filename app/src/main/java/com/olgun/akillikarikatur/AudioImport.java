package com.olgun.akillikarikatur;
import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.*;
import java.util.Arrays;

/** Decode an audio document locally to at most 10 seconds of mono, 44.1 kHz PCM. */
public final class AudioImport {
    private AudioImport(){}
    public static short[] load(Context c,Uri uri)throws Exception{
        MediaExtractor ex=new MediaExtractor();MediaCodec codec=null;boolean started=false;
        try{
            ex.setDataSource(c,uri,null);int track=-1;MediaFormat format=null;
            for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){track=i;format=f;break;}}
            if(track<0)throw new IOException("Dosyada ses parçası yok.");
            ex.selectTrack(track);codec=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));codec.configure(format,null,null,0);codec.start();started=true;
            int rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT),encoding=AudioFormat.ENCODING_PCM_16BIT;
            int target=VideoEncoder.SAMPLE_RATE,limit=target*VideoEncoder.SECONDS,used=0;short[] out=new short[limit];boolean inputEnd=false,outputEnd=false;
            long last=System.nanoTime(),sourceFrames=0;double next=0;short previous=0;MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            while(used<limit&&!outputEnd){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                if(!inputEnd){int ix=codec.dequeueInputBuffer(10000);if(ix>=0){ByteBuffer b=codec.getInputBuffer(ix);b.clear();int bytes=ex.readSampleData(b,0);if(bytes<0){codec.queueInputBuffer(ix,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}else{codec.queueInputBuffer(ix,0,bytes,Math.max(0,ex.getSampleTime()),0);ex.advance();}last=System.nanoTime();}}
                int ix=codec.dequeueOutputBuffer(info,10000);
                if(ix==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    MediaFormat f=codec.getOutputFormat();rate=f.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);encoding=f.containsKey(MediaFormat.KEY_PCM_ENCODING)?f.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;
                    if(rate<=0||channels<1||channels>32)throw new IOException("Geçersiz ses biçimi.");last=System.nanoTime();
                }else if(ix>=0){
                    ByteBuffer b=codec.getOutputBuffer(ix);if(b!=null&&info.size>0){
                        b.position(info.offset);b.limit(info.offset+info.size);b.order(ByteOrder.nativeOrder());
                        int bytes=encoding==AudioFormat.ENCODING_PCM_FLOAT?4:encoding==AudioFormat.ENCODING_PCM_8BIT?1:2;
                        if(encoding!=AudioFormat.ENCODING_PCM_FLOAT&&encoding!=AudioFormat.ENCODING_PCM_8BIT&&encoding!=AudioFormat.ENCODING_PCM_16BIT)throw new IOException("Ses PCM biçimi desteklenmiyor.");
                        while(b.remaining()>=bytes*channels&&used<limit){
                            double sum=0;for(int ch=0;ch<channels;ch++)sum+=encoding==AudioFormat.ENCODING_PCM_FLOAT?b.getFloat()*32767:encoding==AudioFormat.ENCODING_PCM_8BIT?((b.get()&255)-128)*256:b.getShort();
                            short current=AudioMix.clip((float)(sum/channels));
                            if(sourceFrames==0){out[used++]=current;next=rate/(double)target;}
                            else while(next<=sourceFrames&&used<limit){out[used++]=AudioMix.interpolate(previous,current,(float)(next-sourceFrames+1));next+=rate/(double)target;}
                            previous=current;sourceFrames++;
                        }
                    }
                    outputEnd=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(ix,false);last=System.nanoTime();
                }
                if(System.nanoTime()-last>15_000_000_000L)throw new IOException("Ses dosyası çözümlenemedi.");
            }
            if(used==0)throw new IOException("Ses dosyası boş veya desteklenmiyor.");
            return Arrays.copyOf(out,used);
        }finally{if(codec!=null){if(started)try{codec.stop();}catch(Exception ignored){}codec.release();}ex.release();}
    }
}
