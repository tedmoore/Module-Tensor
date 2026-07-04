PShiftDel : MT_Module {

	var synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_pShiftDel,{
				arg inBus,
				outBus = 0,
				gate = 1,
				pauseGate = 1,
				cb;
				var sig, maxDelTime = 5, del, dry;
				// var pitchShift = 0,delTime = 2,inGate = 0,feedback = -10;
				var pitchShift, delTime, inGate, feedback;
				# pitchShift, delTime, inGate, feedback = In.kr(cb,4);
				dry = In.ar(inBus,ModuleTensor.numChannelsPerBus) + PinkNoise.ar(-70.dbamp.dup(ModuleTensor.numChannelsPerBus));
				dry = dry * EnvGen.kr(Env.asr(0.03,1,0.03),inGate);
				del = dry + LocalIn.ar(ModuleTensor.numChannelsPerBus);
				delTime = delTime.lag(0.03) + TRand.kr(0,0.02,Dust.kr(0.5)).lag(1);
				del = DelayC.ar(del.tanh,maxDelTime,min(delTime,maxDelTime) /*+ LFDNoise0.kr(12.reciprocal).range(0,0.1).lag(0.1)*/);
				del = PitchShift.ar(del,0.12231220585509,pow(2,pitchShift/12).lag(0.03));
				del = LeakDC.ar(del);
				LocalOut.ar(del * feedback.dbamp);
				sig = LeakDC.ar(del);
				sig = sig * PauseFreeGate(gate,pauseGate);
				sig = Limiter.ar(sig,-6.dbamp);
				sig = sig.tanh.clip(-1,1);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,4);

		synth = Synth(\cm_pShiftDel,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		// inGate
		MT_Toggle(
			parent: this,
			identifier: \gate,
			states: [["Closed",Color.black,Color.red],["Open",Color.black,Color.green]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		MT_Slider(
			parent: this,
			label: \delTime,
			controlSpec: ControlSpec(0.12,5),
			action: nil,
			initVal: 2,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		MT_Slider(
			parent: this,
			label: \pShift,
			controlSpec: ControlSpec(-12,12),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		MT_Slider(
			parent: this,
			label: \feedback,
			controlSpec: ControlSpec(-10,6,-4),
			action: nil,
			initVal: -10,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		MT_Button(
			parent: this,
			identifier: \reset,
			state: ["Reset"],
			action: {
				saveItems[\feedback].valueAction_(-0.1,StateSaver.active);
				saveItems[\pShift].valueAction_(0,StateSaver.active);
				saveItems[\delTime].valueAction_(rrand(0.5,1.5),StateSaver.active);
			}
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
