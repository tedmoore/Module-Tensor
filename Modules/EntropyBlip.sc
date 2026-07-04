EntropyBlip : MT_Module {

	var synth;

	*initClass {
		StartUp.defer {
			SynthDef(\MT_EntropyBlip,{
				arg gate = 1, pauseGate = 1, inBus, outBus;

				var in = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				var in_mono = Mix(in);
				​var amplitude = Amplitude.kr(in_mono);
				var fft = FFT(LocalBuf(1024), in_mono);
				var entropy = SpectralEntropy.kr(fft,1024,10);//10 bands
				​var sig;
				entropy = entropy * (amplitude.min(0.2)*5.0); //scale by amplitude to avoid low amplitude noise issues
				​			​
				//Out.ar(0,Pan2.ar(0.1*Blip.ar((entropy[0])*200,entropy[1].sqrt)));
				​sig = Splay.ar(0.1*Blip.ar((entropy)*200,entropy.sqrt));

				sig = sig * 10.dbamp;

				sig = sig * PauseFreeGate(gate,pauseGate);

				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		synth = Synth(\MT_EntropyBlip,[\inBus,inBus_,\outBus,outBus_],target);

		action.(this);
	}

	free {
		synth.set(\gate,0);
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}