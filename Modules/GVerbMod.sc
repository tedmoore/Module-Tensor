GVerbMod : MT_Module {

	var synth, cb;

	*initClass {
		StartUp.defer {

			SynthDef(\mod_gverb_2Chan,{
				arg inBus, outBus, gate = 1, pauseGate = 1, cb;
				var	roomSize = 80,
				revTime = 4,
				damp = 0.5,
				dryDamp = 0.5,
				spread = 15,
				earlyRefLevel = -3,
				tailLevel = -3,
				cutoff = 7000,
				sendAmt = -1,
				in,
				sig;

				// 0        1        2     3        4       5             6          7       8
				# roomSize, revTime, damp, dryDamp, spread, earlyRefLevel, tailLevel, cutoff, sendAmt = In.kr(cb,9);

				revTime = revTime.lag(0.1);

				in = In.ar(inBus,2);

				sig = GVerb.ar(
					HPF.ar(in,50) * sendAmt.dbamp.lag(0.03),
					roomSize + 1,
					revTime,
					damp,
					dryDamp,
					spread,
					0,
					earlyRefLevel.dbamp,
					tailLevel.dbamp,
					300
				);
				sig = LPF.ar(sig,cutoff);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,9);

		synth = Synth(\mod_gverb_2Chan,[
			\inBus,inBus_,
			\outBus,outBus_,
			\cb,cb
		],target);

		// room size nb
		this.addSlider(
			label: \roomSize,
			controlSpec: ControlSpec(0.5,300),
			action: nil,
			initVal: 80,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		// rev time NB
		this.addSlider(
			label: \revTime,
			controlSpec: ControlSpec(0.1,7),
			action: nil,
			initVal: 4.85,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		// damp nb
		this.addSlider(
			label: \damp,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0.41,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		// dry damp nb
		this.addSlider(
			label: \dryDamp,
			controlSpec: ControlSpec(0,1),
			action: nil,
			initVal: 0.19,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		// spread nb
		this.addSlider(
			label: \spread,
			controlSpec: ControlSpec(1,15),
			action: nil,
			initVal: 15,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		// early ref level nb
		this.addSlider(
			label: \earlyRef,
			controlSpec: ControlSpec(-60,0),
			action: nil,
			initVal: -9,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(5),synth)
		);

		// tail level nb
		this.addSlider(
			label: \tail,
			controlSpec: ControlSpec(-60,0),
			action: nil,
			initVal: -11,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(6),synth)
		);

		// cutoff
		this.addSlider(
			label: \cutoff,
			controlSpec: ControlSpec(100.0,20000.0,\exp),
			action: nil,
			initVal: 7000,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(7),synth)
		);

		// sendAmt
		this.addSlider(
			label: \sendAmt,
			controlSpec: ControlSpec(-130,0,-3),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(8),synth)
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		synth.set(\gate,0);
		win.close;
		this.removeAssignmentsFromHIDManager;
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
