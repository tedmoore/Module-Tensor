SquishyFB : MT_Module {

	var <synth, cb;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_squishyFb,{
				arg inBus,outBus, gate = 1, pauseGate = 1, cb;
				var sig, in, frontSig, backSig, leftSig, rightSig;

				// var delayTime = 1,feedbackAmount = -6, inGate = 0, panX = 0, panY = 0;

				var delayTime,feedbackAmount,inGate,panX,panY;

				//0         1              2      3    4
				# delayTime,feedbackAmount,inGate,panX,panY = In.kr(cb,5);

				in = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				in = in * EnvGen.kr(Env.asr(0.03,1,0.03),inGate);

				sig = LocalIn.ar(4);

				frontSig = Pan2.ar(sig[0],((panX*2)-1).clip(-1,1)) + Pan2.ar(sig[1],((panX*2)+1).clip(-1.0,1.0));
				backSig = Pan2.ar(sig[2],((panX*2)-1).clip(-1,1)) + Pan2.ar(sig[3],((panX*2)+1).clip(-1.0,1.0));

				sig = frontSig ++ backSig;

				leftSig = Pan2.ar(sig[2],((panY*2)-1).clip(-1,1)) + Pan2.ar(sig[0],((panY*2)+1).clip(-1.0,1.0));
				rightSig = Pan2.ar(sig[3],((panY*2)-1).clip(-1,1)) + Pan2.ar(sig[1],((panY*2)+1).clip(-1.0,1.0));

				sig = [
					leftSig[1],
					rightSig[1],
					leftSig[0],
					rightSig[0]
				];

				sig = DelayC.ar(sig,5,delayTime);
				sig = sig * feedbackAmount.dbamp;
				sig = LeakDC.ar(sig);

				LocalOut.ar(sig + in);

				sig = Compander.ar(sig,sig,-8.dbamp,1,3.reciprocal);

				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
				sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
				Out.ar(outBus,sig);
			}).add;

		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,5);

		synth = Synth(\cm_squishyFb,[\inBus,inBus_,\outBus,outBus_,\cb,cb],target);

		MT_Toggle(
			parent: this,
			identifier: \open,
			states: [["Closed",Color.black,Color.red],["Open",Color.black,Color.green]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		this.addSlider(
			label: \panX,
			controlSpec: ControlSpec(-1,1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		this.addSlider(
			label: \panY,
			controlSpec: ControlSpec(-1,1),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		this.addSlider(
			label: \delayTime,
			controlSpec: ControlSpec(target.server.options.blockSize/target.server.sampleRate,5,\exp),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \feedbackAmount,
			controlSpec: ControlSpec(-80,6),
			action: nil,
			initVal: -6,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		win.close;
		cb.free;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}
