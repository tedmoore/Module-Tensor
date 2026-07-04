RevDelay : MT_Module {

	var listenerSynth, oscResp, buf, privateBus;

	*initClass {
		StartUp.defer {
			SynthDef(\mod_revDel_player,{
				arg buf, inBus, outBus;
				var freq, length, readHead, in, sig, frames;

				frames = BufFrames.kr(buf);

				in = In.ar(inBus,ModuleTensor.numChannelsPerBus).sum / ModuleTensor.numChannelsPerBus;

				RecordBuf.ar(in,buf,loop:0);

				length = BufDur.kr(buf);

				freq = length.reciprocal/2;

				readHead = (frames-1) - Phasor.ar(0,1,0,frames-1);

				sig = BufRd.ar(1,buf,readHead);

				sig = sig * EnvGen.kr(Env([0,0,1,0],[length,0.05,5],[\lin,\lin,-5]),doneAction:2);

				sig = Pan2.ar(sig,Line.kr(Rand(-1.0,1.0),Rand(-1.0,1.0),length+5.05));
				Out.ar(outBus,sig);
			}).add;

			SynthDef(\mod_revDel_listener,{
				arg inBus, privateBus;
				var in, trig;
				in = Mix(In.ar(inBus,ModuleTensor.numChannelsPerBus) / ModuleTensor.numChannelsPerBus);
				trig = Onsets.kr(FFT(LocalBuf(512),in),0.9);
				SendReply.kr(trig,'/mod_revDel_onset');
				Out.ar(privateBus,in);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		privateBus = Bus.audio(target.server);
		buf = Buffer.alloc(target.server,target.server.sampleRate * rrand(0.1,0.3));

		oscResp = OSCFunc({
			arg msg, time, addr, port;
			this.onset(target.server,inBus_,outBus_);
		},"/mod_revDel_onset");

		listenerSynth = Synth(\mod_revDel_listener,[\inBus,inBus_,\privateBus,privateBus],target);

		action.value(this);
	}

	onset {
		arg server, inBus, outBus;
		var thisBuf = buf;
		Synth(\mod_revDel_player,[
			\inBus,privateBus,
			\outBus,outBus,
			\buf,thisBuf
		],listenerSynth,\addAfter).onFree({thisBuf.free});
		buf = Buffer.alloc(server,server.sampleRate * rrand(0.1,0.3));
	}

	free {
		listenerSynth.free;
		oscResp.free;
		privateBus.free;
		this.removeAssignmentsFromHIDManager;
		buf !? _.free;
	}

	run {
		arg bool;

		listenerSynth !? _.run(bool);

		if( bool ){ oscResp.enable }{ oscResp.disable };
	}
}
