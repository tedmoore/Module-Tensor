SineAccum : MT_Module {
	const npeaks = 4;
	var <analysis_synth, cb, group;

	*initClass {
		StartUp.defer {

			SynthDef(\MT_SineAccum_Analysis,{
				arg inbus, freqbus, ampbus;
				var sig = Mix(In.ar(inbus,ModuleTensor.numChannelsPerBus));
				var sinefeature = FluidSineFeature.kr(sig,npeaks).flat;
				var freqs = sinefeature[..(npeaks-1)];
				var amps = sinefeature[npeaks..];
				Out.kr(freqbus,freqs);
				Out.kr(ampbus,amps);
			}).add;

			SynthDef(\MT_SineAccum_Single,{
				arg devbus, freqbus, ampbus, outbus, gate = 1, pauseGate = 1, fadeGate = 1;
				var index = IRand(0,npeaks-1);
				var freq = Select.kr(index,In.kr(freqbus,npeaks));
				var amp = Select.kr(index,In.kr(ampbus,npeaks));
				var dev = In.kr(devbus);
				var pan = LFDNoise1.kr(0.1);
				var sig;

				freq = Latch.kr(freq,1);
				amp = Latch.kr(amp,1);

				freq = freq * (LFDNoise1.kr(0.1) * dev).midiratio;
				sig = SinOsc.ar(freq) * amp;
				sig = sig * PauseFreeGate(gate,pauseGate);
				sig = sig * EnvGen.kr(Env.asr(6,1,8),fadeGate,doneAction:2);
				sig = Pan2.ar(sig,pan);
				Out.ar(outbus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		group = Group(target);

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,(npeaks*2) + 1);

		analysis_synth = Synth(\MT_SineAccum_Analysis,[
			\inbus,inBus_,
			\freqbus,cb.subBus(0,npeaks),
			\ampbus,cb.subBus(npeaks,npeaks)
		],target);

		MT_Button(
			parent: this,
			identifier: \grab,
			state: ["Grab"],
			action: {
				arg but;
				this.grab(outBus_);
			}
		);

		this.addSlider(
			label: \dev,
			controlSpec: ControlSpec(0,3),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(npeaks*2),group)
		);

		MT_Button(
			parent: this,
			identifier: \fade,
			state: ["Fade"],
			action: {
				arg but;
				this.fade;
			}
		);

		this.finishGUI;

		action.(this);
	}

	grab {
		arg outbus;
		Synth(\MT_SineAccum_Single,[
			\freqbus,cb.subBus(0,npeaks),
			\ampbus,cb.subBus(npeaks,npeaks),
			\devbus,cb.subBus(npeaks*2),
			\outbus,outbus
		],group);
	}

	fade {
		group.set(\fadeGate,0);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		analysis_synth.free;
		group.free;
		cb.free;
		win.close;
	}

	run {
		arg bool;
		if(bool){
			group.run(true);
			group.set(\pauseGate,1);
		};
		analysis_synth.run(bool);
		group.set(\pauseGate,bool.asInteger);
	}
}