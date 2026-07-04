ChaosNoise : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_chaosNoise,{
				arg outBus = 0, gate = 1, pauseGate = 1, cb;
				var fc, fm, i, sig, mouse, indexControl, globalControl;

				# indexControl, globalControl = In.kr(cb,2);

				mouse = globalControl * globalControl;
				mouse = Latch.ar(mouse,Dust.kr(5));
				//mouse.poll;
				fc = LFDNoise0.kr(
					LFDNoise1.kr(1.dup(4)).linexp(-1,1,0.3,7) * mouse
				).linexp(-1,1,1,4000 * mouse.linlin(0,1,0.05,1));
				i = TRand.kr(0,10,Dust.kr(8.dup(4) * mouse)) * Latch.kr(indexControl * 4,Dust.kr(3));
				fm = LFDNoise0.kr(20.dup(4) * mouse).linexp(-1,1,27,4000 * mouse.linlin(0,1,0.05,1));
				sig = SinOscFB.ar(fc + SinOscFB.ar(fm,2,i * fm),2);
				sig = LeakDC.ar(sig);
				sig = sig * EnvGen.kr(Env.asr(0.3,1,0.3),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.3,1,0.3),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,2);

		synth = Synth(\cm_chaosNoise,[\outBus,outBus_,\cb,cb],target);

		this.addSlider(
			label: \globalControl,
			controlSpec: ControlSpec(1,0),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \indexControl,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget:SynthParamTarget(cb.subBus(0),synth)
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		cb.free;
		synth.set(\gate,0);
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
