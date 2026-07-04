Chorus : MT_Module {

	var cb,	<synth;

	*initClass {
		StartUp.defer {
			SynthDef(\mod_chorus,{
				arg inBus, outBus, gate = 1, pauseGate = 1, cb;
				var preDelay, speed, depth, phaseDif;
				var in, sig, numDelays = 12;

				# preDelay, speed, depth, phaseDif = In.kr(cb,4);

				in = In.ar(inBus, ModuleTensor.numChannelsPerBus);
				sig = in.collect({
					arg i;
					Mix.fill(numDelays,{
						arg j;
						var mod;
						mod = LFPar.kr(speed * Rand(0.94, 1.06), phaseDif * i).range(0,depth) + preDelay;
						DelayC.ar(i,0.5, mod) * numDelays.reciprocal;
					});
				});

				sig = sig * 20.dbamp;
				sig = Compander.ar(sig,sig,-10.dbamp,1,2.reciprocal);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);

				Out.ar(outBus, sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,4);

		synth = Synth(\mod_chorus,[
			\inBus,inBus_,
			\outBus,outBus_,
			\cb,cb
		],target);

		this.addSlider(\preDelay,ControlSpec(0,0.1),nil,0.08,synthParamTarget:SynthParamTarget(cb.subBus(0),synth));
		this.addSlider(\speed,ControlSpec(0.01,0.1),nil,0.05,synthParamTarget:SynthParamTarget(cb.subBus(1),synth));
		this.addSlider(\depth,ControlSpec(0.01,0.2),nil,0.1,synthParamTarget:SynthParamTarget(cb.subBus(2),synth));
		this.addSlider(\phaseDif,ControlSpec(0,1),nil,0.5,synthParamTarget:SynthParamTarget(cb.subBus(3),synth));

		this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		cb.free;
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
